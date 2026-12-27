package com.zzh.noteflow.kv.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.kv.biz.model.dto.PublishNoteDTO;
import com.zzh.noteflow.kv.biz.service.NoteContentService;
import com.zzh.noteflow.kv.dto.req.AddNoteContentReqDTO;
import org.apache.rocketmq.common.message.Message;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * SaveNoteContentConsumer 零依赖单元测试：
 * 验证事务消息正文非空时解析并持久化至 NoteContentService，空白消息安全忽略。
 */
@ExtendWith(MockitoExtension.class)
class SaveNoteContentConsumerTest {

    @Mock
    private NoteContentService noteContentService;

    @InjectMocks
    private SaveNoteContentConsumer consumer;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @Test
    void onMessage_withValidPayload_shouldSaveNoteContent() {
        String uuid = UUID.randomUUID().toString();
        PublishNoteDTO dto = PublishNoteDTO.builder()
                .id(12345L)
                .contentUuid(uuid)
                .content("事务消息落地 Cassandra 正文")
                .build();
        Message msg = new Message("PublishNoteTransactionTopic", JsonUtils.toJsonString(dto).getBytes(StandardCharsets.UTF_8));

        consumer.onMessage(msg);

        ArgumentCaptor<AddNoteContentReqDTO> captor = ArgumentCaptor.forClass(AddNoteContentReqDTO.class);
        verify(noteContentService).addNoteContent(captor.capture());
        assertEquals(uuid, captor.getValue().getUuid());
        assertEquals("事务消息落地 Cassandra 正文", captor.getValue().getContent());
    }

    @Test
    void onMessage_withBlankPayload_shouldIgnore() {
        Message msg = new Message("PublishNoteTransactionTopic", "   ".getBytes(StandardCharsets.UTF_8));
        consumer.onMessage(msg);
        verify(noteContentService, never()).addNoteContent(any());
    }
}
