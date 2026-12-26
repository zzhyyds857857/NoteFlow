package com.zzh.noteflow.note.biz.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.domain.mapper.TopicDOMapper;
import com.zzh.noteflow.note.biz.enums.NoteTypeEnum;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.dto.PublishNoteReqDTO;
import com.zzh.noteflow.note.biz.rpc.DistributedIdGeneratorRpcService;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * NoteServiceImpl 事务消息发布单元测试：
 * 验证本地事务回滚时接口正确抛出 NOTE_PUBLISH_FAIL，而不是静默返回成功。
 */
@ExtendWith(MockitoExtension.class)
class NoteServiceImplTest {

    @Mock
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;

    @Mock
    private TopicDOMapper topicDOMapper;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private NoteServiceImpl noteService;

    @BeforeAll
    static void initJsonUtils() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @BeforeEach
    void setUp() {
        LoginUserContextHolder.setUserId(104L);
    }

    @AfterEach
    void tearDown() {
        LoginUserContextHolder.remove();
    }

    @Test
    void publishNote_whenLocalTransactionRollback_shouldThrowNotePublishFail() {
        when(distributedIdGeneratorRpcService.getSnowflakeId()).thenReturn("2100000000000009999");
        when(topicDOMapper.selectNameByPrimaryKey(1L)).thenReturn("技术分享");

        TransactionSendResult rollbackResult = new TransactionSendResult();
        rollbackResult.setLocalTransactionState(LocalTransactionState.ROLLBACK_MESSAGE);
        when(rocketMQTemplate.sendMessageInTransaction(eq(MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION), any(Message.class), isNull()))
                .thenReturn(rollbackResult);

        PublishNoteReqDTO req = PublishNoteReqDTO.builder()
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("事务回滚测试")
                .content("带正文的笔记走事务消息")
                .topicId(1L)
                .build();

        BizException ex = assertThrows(BizException.class, () -> noteService.publishNote(req));
        assertEquals(ResponseCodeEnum.NOTE_PUBLISH_FAIL.getErrorCode(), ex.getErrorCode());
    }

    @Test
    void publishNote_whenLocalTransactionCommit_shouldReturnSuccess() {
        when(distributedIdGeneratorRpcService.getSnowflakeId()).thenReturn("2100000000000009998");
        when(topicDOMapper.selectNameByPrimaryKey(1L)).thenReturn("技术分享");

        TransactionSendResult commitResult = new TransactionSendResult();
        commitResult.setLocalTransactionState(LocalTransactionState.COMMIT_MESSAGE);
        when(rocketMQTemplate.sendMessageInTransaction(eq(MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION), any(Message.class), isNull()))
                .thenReturn(commitResult);

        PublishNoteReqDTO req = PublishNoteReqDTO.builder()
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("事务提交测试")
                .content("带正文的笔记走事务消息")
                .topicId(1L)
                .build();

        Response<Void> rsp = noteService.publishNote(req);
        assertTrue(rsp.isSuccess());
    }
}
