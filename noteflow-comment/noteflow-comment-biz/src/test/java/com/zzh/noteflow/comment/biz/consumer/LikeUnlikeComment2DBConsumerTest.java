package com.zzh.noteflow.comment.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.constant.MQConstants;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentLikeDOMapper;
import com.zzh.noteflow.comment.biz.enums.LikeUnlikeCommentTypeEnum;
import com.zzh.noteflow.comment.biz.model.dto.LikeUnlikeCommentMqDTO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LikeUnlikeComment2DBConsumerTest {

    @Mock
    private CommentLikeDOMapper commentLikeDOMapper;

    @InjectMocks
    private LikeUnlikeComment2DBConsumer consumer;

    private SimpleMeterRegistry meterRegistry;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        ReflectionTestUtils.setField(consumer, "meterRegistry", meterRegistry);
    }

    private MessageExt buildMessage(LikeUnlikeCommentMqDTO dto, String tag, String traceId) {
        MessageExt msg = new MessageExt();
        msg.setTags(tag);
        msg.setBody(JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));
        if (traceId != null) {
            msg.putUserProperty(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
        return msg;
    }

    @Test
    @SuppressWarnings("unchecked")
    void consumeMessages_shouldMergeLatestOpSortByUniqueKeyPropagateTraceIdAndRecordMetrics() {
        LocalDateTime t1 = LocalDateTime.of(2026, 12, 28, 10, 0, 1);
        LocalDateTime t2 = LocalDateTime.of(2026, 12, 28, 10, 0, 2);
        LocalDateTime t3 = LocalDateTime.of(2026, 12, 28, 10, 0, 3);

        // 故意乱序输入，并包含同用户对同评论的连续切换（点赞 -> 取消 -> 点赞，终态应为点赞 t3）
        LikeUnlikeCommentMqDTO u20c200Like = LikeUnlikeCommentMqDTO.builder()
                .userId(20L).commentId(200L).type(LikeUnlikeCommentTypeEnum.LIKE.getCode()).createTime(t1).build();
        LikeUnlikeCommentMqDTO u10c300LikeOld = LikeUnlikeCommentMqDTO.builder()
                .userId(10L).commentId(300L).type(LikeUnlikeCommentTypeEnum.LIKE.getCode()).createTime(t1).build();
        LikeUnlikeCommentMqDTO u10c300UnlikeMid = LikeUnlikeCommentMqDTO.builder()
                .userId(10L).commentId(300L).type(LikeUnlikeCommentTypeEnum.UNLIKE.getCode()).createTime(t2).build();
        LikeUnlikeCommentMqDTO u10c300LikeLatest = LikeUnlikeCommentMqDTO.builder()
                .userId(10L).commentId(300L).type(LikeUnlikeCommentTypeEnum.LIKE.getCode()).createTime(t3).build();
        LikeUnlikeCommentMqDTO u10c100Like = LikeUnlikeCommentMqDTO.builder()
                .userId(10L).commentId(100L).type(LikeUnlikeCommentTypeEnum.LIKE.getCode()).createTime(t1).build();

        // 两组取消点赞（故意倒序，期望 batchDelete 按 (userId, commentId) 升序）
        LikeUnlikeCommentMqDTO u30c500Unlike = LikeUnlikeCommentMqDTO.builder()
                .userId(30L).commentId(500L).type(LikeUnlikeCommentTypeEnum.UNLIKE.getCode()).createTime(t2).build();
        LikeUnlikeCommentMqDTO u15c600Unlike = LikeUnlikeCommentMqDTO.builder()
                .userId(15L).commentId(600L).type(LikeUnlikeCommentTypeEnum.UNLIKE.getCode()).createTime(t2).build();

        AtomicReference<String> observedTraceId = new AtomicReference<>();
        AtomicReference<String> observedMdcTraceId = new AtomicReference<>();
        doAnswer(inv -> {
            observedTraceId.set(TraceIdContextHolder.getTraceId());
            observedMdcTraceId.set(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
            return 3;
        }).when(commentLikeDOMapper).batchInsert(anyList());

        ConsumeOrderlyStatus status = consumer.consumeMessages(List.of(
                buildMessage(u20c200Like, MQConstants.TAG_LIKE, "trace-comment-like-01"),
                buildMessage(u10c300LikeOld, MQConstants.TAG_LIKE, null),
                buildMessage(u10c300UnlikeMid, MQConstants.TAG_UNLIKE, null),
                buildMessage(u10c300LikeLatest, MQConstants.TAG_LIKE, null),
                buildMessage(u10c100Like, MQConstants.TAG_LIKE, null),
                buildMessage(u30c500Unlike, MQConstants.TAG_UNLIKE, null),
                buildMessage(u15c600Unlike, MQConstants.TAG_UNLIKE, null)
        ));

        assertEquals(ConsumeOrderlyStatus.SUCCESS, status);
        assertEquals("trace-comment-like-01", observedTraceId.get());
        assertEquals("trace-comment-like-01", observedMdcTraceId.get());
        assertNull(TraceIdContextHolder.getTraceId());
        assertNull(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));

        // 校验 batchDelete 按 (userId, commentId) 升序
        ArgumentCaptor<List<LikeUnlikeCommentMqDTO>> deleteCaptor = ArgumentCaptor.forClass(List.class);
        verify(commentLikeDOMapper).batchDelete(deleteCaptor.capture());
        List<LikeUnlikeCommentMqDTO> deleted = deleteCaptor.getValue();
        assertEquals(2, deleted.size());
        assertEquals(15L, deleted.get(0).getUserId());
        assertEquals(600L, deleted.get(0).getCommentId());
        assertEquals(30L, deleted.get(1).getUserId());
        assertEquals(500L, deleted.get(1).getCommentId());

        // 校验 batchInsert 合并终态后按 (userId, commentId) 升序：(10,100) -> (10,300) -> (20,200)
        ArgumentCaptor<List<LikeUnlikeCommentMqDTO>> insertCaptor = ArgumentCaptor.forClass(List.class);
        verify(commentLikeDOMapper).batchInsert(insertCaptor.capture());
        List<LikeUnlikeCommentMqDTO> inserted = insertCaptor.getValue();
        assertEquals(3, inserted.size());
        assertEquals(10L, inserted.get(0).getUserId());
        assertEquals(100L, inserted.get(0).getCommentId());
        assertEquals(10L, inserted.get(1).getUserId());
        assertEquals(300L, inserted.get(1).getCommentId());
        assertEquals(t3, inserted.get(1).getCreateTime());
        assertEquals(20L, inserted.get(2).getUserId());
        assertEquals(200L, inserted.get(2).getCommentId());

        // 校验 Micrometer 指标（本批次原始消息数 7）
        assertEquals(7.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE, "result", "success").count());
        assertEquals(1L, meterRegistry.timer("noteflow_mq_consume_duration",
                "topic", MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE, "result", "success").count());
    }

    @Test
    void consumeMessages_whenMapperThrows_shouldSuspendQueueAndRecordFailMetric() {
        LikeUnlikeCommentMqDTO dto = LikeUnlikeCommentMqDTO.builder()
                .userId(10L).commentId(100L).type(LikeUnlikeCommentTypeEnum.LIKE.getCode())
                .createTime(LocalDateTime.now()).build();
        when(commentLikeDOMapper.batchInsert(anyList())).thenThrow(new RuntimeException("MySQL timeout"));

        ConsumeOrderlyStatus status = consumer.consumeMessages(List.of(
                buildMessage(dto, MQConstants.TAG_LIKE, "trace-comment-like-err")
        ));

        assertEquals(ConsumeOrderlyStatus.SUSPEND_CURRENT_QUEUE_A_MOMENT, status);
        assertNull(TraceIdContextHolder.getTraceId());
        assertEquals(1.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE, "result", "fail").count());
        assertEquals(1L, meterRegistry.timer("noteflow_mq_consume_duration",
                "topic", MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE, "result", "fail").count());
    }
}
