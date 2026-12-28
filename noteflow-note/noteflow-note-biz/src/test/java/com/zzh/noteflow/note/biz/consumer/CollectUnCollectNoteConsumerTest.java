package com.zzh.noteflow.note.biz.consumer;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.enums.CollectUnCollectNoteTypeEnum;
import com.zzh.noteflow.note.biz.model.dto.mq.CollectUnCollectNoteMqDTO;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CollectUnCollectNoteConsumer 零依赖单元测试：
 * 1. UTF-8 解码与 TraceId 透传至下游计数 MQ，并在消费完成后清理上下文；
 * 2. 收藏/取消收藏分别记录 Micrometer 成功/失败消费指标。
 */
@ExtendWith(MockitoExtension.class)
class CollectUnCollectNoteConsumerTest {

    @Mock
    private NoteCollectionDOMapper noteCollectionDOMapper;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private CollectUnCollectNoteConsumer consumer;

    private SimpleMeterRegistry meterRegistry;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), NoteCollectionDO.class);
    }

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        ReflectionTestUtils.setField(consumer, "meterRegistry", meterRegistry);
    }

    @AfterEach
    void tearDown() {
        TraceIdContextHolder.clear();
    }

    @Test
    void onMessage_collect_shouldPropagateTraceIdAndRecordSuccessMetrics() {
        CollectUnCollectNoteMqDTO dto = CollectUnCollectNoteMqDTO.builder()
                .userId(101L)
                .noteId(202L)
                .type(CollectUnCollectNoteTypeEnum.COLLECT.getCode())
                .createTime(LocalDateTime.of(2026, 12, 28, 12, 0))
                .noteCreatorId(303L)
                .build();
        Message mqMsg = new Message(
                MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                MQConstants.TAG_COLLECT,
                JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));
        mqMsg.putUserProperty(GlobalConstants.TRACE_ID_HEADER, "trace-collect-001");

        when(noteCollectionDOMapper.insertOrUpdate(any(NoteCollectionDO.class))).thenReturn(1);

        consumer.onMessage(mqMsg);

        ArgumentCaptor<org.springframework.messaging.Message<String>> msgCaptor = ArgumentCaptor.forClass(org.springframework.messaging.Message.class);
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_NOTE_COLLECT), msgCaptor.capture(), any(SendCallback.class));
        assertEquals("trace-collect-001", msgCaptor.getValue().getHeaders().get(GlobalConstants.TRACE_ID_HEADER));
        assertNull(TraceIdContextHolder.getTraceId());

        assertEquals(1.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                "result", "success").count());
        assertEquals(1L, meterRegistry.timer("noteflow_mq_consume_duration",
                "topic", MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                "result", "success").count());
    }

    @Test
    void onMessage_unCollect_whenDbFails_shouldRecordFailMetricAndRethrow() {
        CollectUnCollectNoteMqDTO dto = CollectUnCollectNoteMqDTO.builder()
                .userId(101L)
                .noteId(202L)
                .type(CollectUnCollectNoteTypeEnum.UN_COLLECT.getCode())
                .createTime(LocalDateTime.of(2026, 12, 28, 12, 5))
                .noteCreatorId(303L)
                .build();
        Message mqMsg = new Message(
                MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                MQConstants.TAG_UN_COLLECT,
                JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));
        mqMsg.putUserProperty(GlobalConstants.TRACE_ID_HEADER, "trace-collect-err");

        when(noteCollectionDOMapper.update(isNull(), any())).thenThrow(new RuntimeException("db down"));

        assertThrows(RuntimeException.class, () -> consumer.onMessage(mqMsg));
        assertNull(TraceIdContextHolder.getTraceId());
        assertEquals(1.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                "result", "fail").count());
    }
}
