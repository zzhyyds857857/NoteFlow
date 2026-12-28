package com.zzh.noteflow.user.relation.biz.consumer;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.common.util.concurrent.RateLimiter;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.user.relation.biz.constant.MQConstants;
import com.zzh.noteflow.user.relation.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FansDO;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FollowingDO;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FansDOMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FollowingDOMapper;
import com.zzh.noteflow.user.relation.biz.enums.FollowUnfollowTypeEnum;
import com.zzh.noteflow.user.relation.biz.model.dto.CountFollowUnfollowMqDTO;
import com.zzh.noteflow.user.relation.biz.model.dto.UnfollowUserMqDTO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * FollowUnfollowConsumer 零依赖单元测试：
 * 1. 取关成功时正确提交事务、清理被取关用户粉丝 ZSet、向关注/粉丝计数 Topic 发送 UNFOLLOW 扣减消息并透传 TraceId；
 * 2. DB 未命中删除记录时幂等跳过 Redis 与计数 MQ；
 * 3. Micrometer 消费指标正确记录。
 */
@ExtendWith(MockitoExtension.class)
class FollowUnfollowConsumerTest {

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private FollowingDOMapper followingDOMapper;

    @Mock
    private FansDOMapper fansDOMapper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ZSetOperations<String, Object> zSetOperations;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private FollowUnfollowConsumer consumer;

    private SimpleMeterRegistry meterRegistry;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
        MybatisConfiguration config = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, ""), FollowingDO.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, ""), FansDO.class);
    }

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        ReflectionTestUtils.setField(consumer, "rateLimiter", RateLimiter.create(5000));
        ReflectionTestUtils.setField(consumer, "meterRegistry", meterRegistry);
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
    }

    @AfterEach
    void tearDown() {
        TraceIdContextHolder.clear();
    }

    @Test
    void onMessage_unfollow_shouldRemoveFansZSetAndSendCountMqWithTraceId() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        when(followingDOMapper.delete(any())).thenReturn(1);
        when(fansDOMapper.delete(any())).thenReturn(1);

        UnfollowUserMqDTO dto = UnfollowUserMqDTO.builder()
                .userId(104L)
                .unfollowUserId(205L)
                .createTime(LocalDateTime.of(2026, 12, 28, 13, 0))
                .build();
        Message mqMsg = new Message(
                MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW,
                MQConstants.TAG_UNFOLLOW,
                JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));
        mqMsg.putUserProperty(GlobalConstants.TRACE_ID_HEADER, "trace-unfollow-888");

        consumer.onMessage(mqMsg);

        verify(zSetOperations).remove(RedisKeyConstants.buildUserFansKey(205L), 104L);

        ArgumentCaptor<org.springframework.messaging.Message<String>> followingCaptor = ArgumentCaptor.forClass(org.springframework.messaging.Message.class);
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_FOLLOWING), followingCaptor.capture(), any(SendCallback.class));
        assertEquals("trace-unfollow-888", followingCaptor.getValue().getHeaders().get(GlobalConstants.TRACE_ID_HEADER));
        CountFollowUnfollowMqDTO countDto = JsonUtils.parseObject(followingCaptor.getValue().getPayload(), CountFollowUnfollowMqDTO.class);
        assertEquals(104L, countDto.getUserId());
        assertEquals(205L, countDto.getTargetUserId());
        assertEquals(FollowUnfollowTypeEnum.UNFOLLOW.getCode(), countDto.getType());

        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_FANS), any(org.springframework.messaging.Message.class), any(SendCallback.class));
        assertNull(TraceIdContextHolder.getTraceId());

        assertEquals(1.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW,
                "result", "success").count());
    }

    @Test
    void onMessage_unfollow_whenNoRowDeleted_shouldSkipRedisAndCountMq() {
        when(followingDOMapper.delete(any())).thenReturn(0);

        UnfollowUserMqDTO dto = UnfollowUserMqDTO.builder()
                .userId(104L)
                .unfollowUserId(205L)
                .createTime(LocalDateTime.of(2026, 12, 28, 13, 1))
                .build();
        Message mqMsg = new Message(
                MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW,
                MQConstants.TAG_UNFOLLOW,
                JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));

        consumer.onMessage(mqMsg);

        verify(fansDOMapper, never()).delete(any());
        verify(redisTemplate, never()).opsForZSet();
        verify(rocketMQTemplate, never()).asyncSend(anyString(), any(org.springframework.messaging.Message.class), any(SendCallback.class));
    }
}
