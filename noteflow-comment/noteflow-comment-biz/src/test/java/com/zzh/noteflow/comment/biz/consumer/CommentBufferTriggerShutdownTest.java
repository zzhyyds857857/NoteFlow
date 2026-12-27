package com.zzh.noteflow.comment.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import jakarta.annotation.PreDestroy;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * noteflow-comment 全部 2 个 BufferTrigger 消费者优雅停机刷盘零依赖单元测试：
 * 验证 CommentHeatUpdateConsumer 与 OneLevelCommentFirstReplyCommentIdUpdateConsumer
 * 均标注 @PreDestroy、触发 manuallyDoTrigger()，并对刷盘异常做好安全兜底。
 */
class CommentBufferTriggerShutdownTest {

    @Test
    void allCommentBufferTriggerConsumers_shouldHavePreDestroyAndFlushSafely() throws Exception {
        List<Object> consumers = List.of(
                new CommentHeatUpdateConsumer(),
                new OneLevelCommentFirstReplyCommentIdUpdateConsumer()
        );

        for (Object consumer : consumers) {
            Method destroyMethod = consumer.getClass().getDeclaredMethod("destroy");
            assertTrue(destroyMethod.isAnnotationPresent(PreDestroy.class),
                    consumer.getClass().getSimpleName() + "#destroy 必须标注 @PreDestroy");

            @SuppressWarnings("unchecked")
            BufferTrigger<String> mockTrigger = mock(BufferTrigger.class);
            ReflectionTestUtils.setField(consumer, "bufferTrigger", mockTrigger);

            destroyMethod.invoke(consumer);
            verify(mockTrigger, times(1)).manuallyDoTrigger();

            doThrow(new RuntimeException("simulated shutdown flush failure")).when(mockTrigger).manuallyDoTrigger();
            assertDoesNotThrow(() -> destroyMethod.invoke(consumer));
        }
    }
}
