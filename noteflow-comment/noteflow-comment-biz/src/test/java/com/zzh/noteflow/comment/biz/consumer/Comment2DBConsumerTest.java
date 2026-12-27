package com.zzh.noteflow.comment.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.constant.MQConstants;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.CommentDO;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentDOMapper;
import com.zzh.noteflow.comment.biz.enums.CommentLevelEnum;
import com.zzh.noteflow.comment.biz.model.bo.CommentBO;
import com.zzh.noteflow.comment.biz.model.dto.PublishCommentMqDTO;
import com.zzh.noteflow.comment.biz.rpc.KeyValueRpcService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.messaging.Message;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Comment2DBConsumerTest {

    @Mock
    private CommentDOMapper commentDOMapper;

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private KeyValueRpcService keyValueRpcService;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @InjectMocks
    private Comment2DBConsumer consumer;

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
        lenient().when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
    }

    private MessageExt buildMessage(PublishCommentMqDTO dto, String traceId) {
        MessageExt msg = new MessageExt();
        msg.setBody(JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));
        if (traceId != null) {
            msg.putUserProperty(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
        return msg;
    }

    @Test
    @SuppressWarnings("unchecked")
    void consumeMessages_shouldPersistOneAndTwoLevelCommentsResolveRootParentSyncZSetAndRecordMetrics() {
        LocalDateTime now = LocalDateTime.now();
        // 一级评论（带正文）
        PublishCommentMqDTO oneLevel = PublishCommentMqDTO.builder()
                .commentId(1001L).noteId(500L).creatorId(10L).content("一级评论内容").createTime(now).build();
        // 二级评论回复二级评论 900（其顶层一级父评论为 800），无正文（纯图片）
        PublishCommentMqDTO replyToTwoLevel = PublishCommentMqDTO.builder()
                .commentId(1002L).noteId(500L).creatorId(11L).replyCommentId(900L)
                .imageUrl("https://cdn.example.com/img.png").content("").createTime(now).build();

        CommentDO repliedTwoLevel = new CommentDO();
        repliedTwoLevel.setId(900L);
        repliedTwoLevel.setLevel(CommentLevelEnum.TWO.getCode());
        repliedTwoLevel.setParentId(800L);
        repliedTwoLevel.setUserId(22L);
        when(commentDOMapper.selectByCommentIds(List.of(900L))).thenReturn(List.of(repliedTwoLevel));
        when(commentDOMapper.batchInsert(anyList())).thenReturn(2);

        ConsumeConcurrentlyStatus status = consumer.consumeMessages(List.of(
                buildMessage(oneLevel, "trace-comment-01"),
                buildMessage(replyToTwoLevel, null)
        ));

        assertEquals(ConsumeConcurrentlyStatus.CONSUME_SUCCESS, status);

        ArgumentCaptor<List<CommentBO>> boCaptor = ArgumentCaptor.forClass(List.class);
        verify(commentDOMapper).batchInsert(boCaptor.capture());
        List<CommentBO> inserted = boCaptor.getValue();
        assertEquals(2, inserted.size());

        CommentBO bo1 = inserted.get(0);
        assertEquals(CommentLevelEnum.ONE.getCode(), bo1.getLevel());
        assertEquals(500L, bo1.getParentId());
        assertEquals(Boolean.FALSE, bo1.getIsContentEmpty());
        assertNotNull(bo1.getContentUuid());

        CommentBO bo2 = inserted.get(1);
        assertEquals(CommentLevelEnum.TWO.getCode(), bo2.getLevel());
        assertEquals(800L, bo2.getParentId()); // 归并到顶层一级评论
        assertEquals(900L, bo2.getReplyCommentId());
        assertEquals(22L, bo2.getReplyUserId());
        assertEquals(Boolean.TRUE, bo2.getIsContentEmpty());

        // 仅非空正文写入 KV
        ArgumentCaptor<List<CommentBO>> kvCaptor = ArgumentCaptor.forClass(List.class);
        verify(keyValueRpcService).batchSaveCommentContent(kvCaptor.capture());
        assertEquals(1, kvCaptor.getValue().size());
        assertEquals(1001L, kvCaptor.getValue().get(0).getId());

        // 一级评论同步热点 ZSet + 异步发送计数 MQ
        verify(redisTemplate).execute(any(RedisScript.class),
                eq(List.of(RedisKeyConstants.buildCommentListKey(500L))), eq(1001L), eq(0));
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_NOTE_COMMENT), any(Message.class), any(SendCallback.class));

        // 校验 Micrometer 消费成功计数为 2
        assertEquals(2.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_PUBLISH_COMMENT, "result", "success").count());
    }

    @Test
    void consumeMessages_whenTransactionFails_shouldReturnReconsumeLaterAndRecordFailMetric() {
        PublishCommentMqDTO dto = PublishCommentMqDTO.builder()
                .commentId(2001L).noteId(500L).creatorId(10L).content("触发异常").createTime(LocalDateTime.now()).build();
        when(commentDOMapper.batchInsert(anyList())).thenThrow(new RuntimeException("DB down"));

        ConsumeConcurrentlyStatus status = consumer.consumeMessages(List.of(buildMessage(dto, "trace-fail-01")));

        assertEquals(ConsumeConcurrentlyStatus.RECONSUME_LATER, status);
        verify(rocketMQTemplate, never()).asyncSend(anyString(), any(Message.class), any(SendCallback.class));
        assertEquals(1.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_PUBLISH_COMMENT, "result", "fail").count());
    }
}
