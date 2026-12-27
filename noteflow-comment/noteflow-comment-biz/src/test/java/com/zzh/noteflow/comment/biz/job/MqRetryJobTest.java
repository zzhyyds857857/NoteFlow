package com.zzh.noteflow.comment.biz.job;

import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.MqSendFailDO;
import com.zzh.noteflow.comment.biz.domain.mapper.MqSendFailDOMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.messaging.Message;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * MqRetryJob 单元测试：
 * 1. 未抢到分布式锁时直接跳过扫表；
 * 2. 抢到锁后发送成功删除记录并释放锁；
 * 3. 发送失败时递增 retryCount；
 * 4. 达到最大重试次数后标记死信状态（STATUS_DEAD_LETTER），防止毒丸消息无限阻塞。
 */
@ExtendWith(MockitoExtension.class)
class MqRetryJobTest {

    @Mock
    private MqSendFailDOMapper mqSendFailDOMapper;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private MqRetryJob mqRetryJob;

    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        mqRetryJob.bindMeterRegistry(meterRegistry);
        ReflectionTestUtils.setField(mqRetryJob, "maxRetryAttempts", 5);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void retrySendMq_whenLockNotAcquired_shouldSkipScan() {
        when(valueOperations.setIfAbsent(eq(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY), anyString(), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.FALSE);

        mqRetryJob.retrySendMq();

        verify(mqSendFailDOMapper, never()).selectList(any());
        verify(redisTemplate, never()).execute(any(RedisScript.class), anyList(), any());
    }

    @Test
    void retrySendMq_whenSendSucceeds_shouldDeleteRecordAndReleaseLock() {
        when(valueOperations.setIfAbsent(eq(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY), anyString(), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.TRUE);

        MqSendFailDO record = new MqSendFailDO();
        record.setId(10L);
        record.setTopic("CommentPublishTopic");
        record.setBodyJson("{\"commentId\":1}");
        record.setRetryCount(0);
        record.setStatus(MqSendFailDO.STATUS_PENDING);
        when(mqSendFailDOMapper.selectList(any())).thenReturn(List.of(record));

        mqRetryJob.retrySendMq();

        verify(rocketMQTemplate).syncSend(eq("CommentPublishTopic"), any(Message.class));
        verify(mqSendFailDOMapper).deleteById(10L);
        verify(mqSendFailDOMapper, never()).updateById(any());
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY)), anyString());
    }

    @Test
    void retrySendMq_whenSendFailsBelowLimit_shouldIncrementRetryCountAndKeepPending() {
        when(valueOperations.setIfAbsent(eq(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY), anyString(), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.TRUE);

        MqSendFailDO record = new MqSendFailDO();
        record.setId(11L);
        record.setTopic("CommentPublishTopic");
        record.setBodyJson("{\"commentId\":2}");
        record.setRetryCount(2);
        record.setStatus(MqSendFailDO.STATUS_PENDING);
        when(mqSendFailDOMapper.selectList(any())).thenReturn(List.of(record));
        doThrow(new RuntimeException("MQ broker down")).when(rocketMQTemplate).syncSend(anyString(), any(Message.class));

        mqRetryJob.retrySendMq();

        ArgumentCaptor<MqSendFailDO> captor = ArgumentCaptor.forClass(MqSendFailDO.class);
        verify(mqSendFailDOMapper).updateById(captor.capture());
        assertEquals(3, captor.getValue().getRetryCount());
        assertEquals(MqSendFailDO.STATUS_PENDING, captor.getValue().getStatus());
        assertNotNull(captor.getValue().getUpdateTime());
    }

    @Test
    void retrySendMq_whenReachingMaxAttempts_shouldMarkDeadLetter() {
        when(valueOperations.setIfAbsent(eq(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY), anyString(), anyLong(), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.TRUE);

        MqSendFailDO record = new MqSendFailDO();
        record.setId(12L);
        record.setTopic("CommentPublishTopic");
        record.setBodyJson("{\"commentId\":3}");
        record.setRetryCount(4);
        record.setStatus(MqSendFailDO.STATUS_PENDING);
        when(mqSendFailDOMapper.selectList(any())).thenReturn(List.of(record));
        doThrow(new RuntimeException("poison payload")).when(rocketMQTemplate).syncSend(anyString(), any(Message.class));

        mqRetryJob.retrySendMq();

        ArgumentCaptor<MqSendFailDO> captor = ArgumentCaptor.forClass(MqSendFailDO.class);
        verify(mqSendFailDOMapper).updateById(captor.capture());
        assertEquals(5, captor.getValue().getRetryCount());
        assertEquals(MqSendFailDO.STATUS_DEAD_LETTER, captor.getValue().getStatus());
        verify(mqSendFailDOMapper, never()).deleteById(anyLong());
        assertEquals(1.0, meterRegistry.counter("noteflow_mq_retry_result_total", "result", "dead_letter").count());
        assertEquals(1.0, meterRegistry.find("noteflow_mq_retry_dead_letter_gauge").gauge().value());
        assertEquals(1.0, meterRegistry.find("noteflow_mq_retry_pending_gauge").gauge().value());
    }
}
