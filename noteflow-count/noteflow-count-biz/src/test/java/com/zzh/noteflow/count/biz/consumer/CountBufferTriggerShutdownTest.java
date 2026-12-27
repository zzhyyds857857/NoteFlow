package com.zzh.noteflow.count.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.phantomthief.collection.BufferTrigger;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.biz.constant.MQConstants;
import com.zzh.noteflow.count.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.count.biz.enums.LikeUnlikeNoteTypeEnum;
import com.zzh.noteflow.count.biz.model.dto.CountLikeUnlikeNoteMqDTO;
import jakarta.annotation.PreDestroy;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * noteflow-count 全量 6 个 BufferTrigger 消费者优雅停机刷盘零依赖单元测试：
 * 1. 验证长 linger 窗口内未满批的残留消息，在调用 @PreDestroy destroy() 时立即刷盘（不丢数据）；
 * 2. 验证全部 6 个计数消费者均标注 @PreDestroy 且委托 bufferTrigger.manuallyDoTrigger()；
 * 3. 验证刷盘异常时被安全兜底捕获，不阻断 Spring 容器其余 Bean 销毁流程。
 */
@ExtendWith(MockitoExtension.class)
class CountBufferTriggerShutdownTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @Test
    void destroy_withRealBufferTrigger_shouldFlushBufferedMessagesImmediatelyBeforeLingerExpires() {
        CountNoteLikeConsumer consumer = new CountNoteLikeConsumer();
        ReflectionTestUtils.setField(consumer, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(consumer, "rocketMQTemplate", rocketMQTemplate);

        // 替换为 10 分钟超长 linger 窗口的真实 BufferTrigger，模拟停机时尚未满批/未到定时刷盘的场景
        BufferTrigger<String> longLingerTrigger = BufferTrigger.<String>batchBlocking()
                .bufferSize(100)
                .batchSize(1000)
                .linger(Duration.ofMinutes(10))
                .setConsumerEx(consumer::consumeMessage)
                .build();
        ReflectionTestUtils.setField(consumer, "bufferTrigger", longLingerTrigger);

        String noteKey = RedisKeyConstants.buildCountNoteKey(888L);
        String userKey = RedisKeyConstants.buildCountUserKey(66L);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.hasKey(noteKey)).thenReturn(true);
        when(redisTemplate.hasKey(userKey)).thenReturn(true);

        consumer.onMessage(JsonUtils.toJsonString(CountLikeUnlikeNoteMqDTO.builder()
                .userId(1L).noteId(888L).noteCreatorId(66L).type(LikeUnlikeNoteTypeEnum.LIKE.getCode()).build()));
        consumer.onMessage(JsonUtils.toJsonString(CountLikeUnlikeNoteMqDTO.builder()
                .userId(2L).noteId(888L).noteCreatorId(66L).type(LikeUnlikeNoteTypeEnum.LIKE.getCode()).build()));

        // 未满批且未到 linger 窗口，此时尚未触发刷盘
        verify(hashOperations, never()).increment(anyString(), any(), anyLong());
        verify(rocketMQTemplate, never()).asyncSend(anyString(), any(Message.class), any(SendCallback.class));

        // 模拟 Spring 优雅停机回调 @PreDestroy
        consumer.destroy();

        // 2 条残留点赞被立即聚合刷出到 Redis 与落库 MQ
        verify(hashOperations).increment(noteKey, RedisKeyConstants.FIELD_LIKE_TOTAL, 2);
        verify(hashOperations).increment(userKey, RedisKeyConstants.FIELD_LIKE_TOTAL, 2);
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_NOTE_LIKE_2_DB), any(Message.class), any(SendCallback.class));
    }

    @Test
    void allSixCountConsumers_shouldHavePreDestroyAndInvokeManuallyDoTriggerSafely() throws Exception {
        List<Object> consumers = List.of(
                new CountNoteLikeConsumer(),
                new CountNoteCollectConsumer(),
                new CountNoteCommentConsumer(),
                new CountNoteChildCommentConsumer(),
                new CountCommentLikeConsumer(),
                new CountFansConsumer()
        );

        for (Object consumer : consumers) {
            Method destroyMethod = consumer.getClass().getDeclaredMethod("destroy");
            assertTrue(destroyMethod.isAnnotationPresent(PreDestroy.class),
                    consumer.getClass().getSimpleName() + "#destroy 必须标注 @PreDestroy");

            @SuppressWarnings("unchecked")
            BufferTrigger<String> mockTrigger = mock(BufferTrigger.class);
            ReflectionTestUtils.setField(consumer, "bufferTrigger", mockTrigger);

            // 正常刷盘
            destroyMethod.invoke(consumer);
            verify(mockTrigger, times(1)).manuallyDoTrigger();

            // 异常兜底：不向上抛出
            doThrow(new RuntimeException("simulated shutdown error")).when(mockTrigger).manuallyDoTrigger();
            assertDoesNotThrow(() -> destroyMethod.invoke(consumer));
        }
    }
}
