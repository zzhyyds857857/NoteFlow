package com.zzh.noteflow.comment.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.constant.MQConstants;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.CommentDO;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentDOMapper;
import com.zzh.noteflow.comment.biz.domain.mapper.NoteCountDOMapper;
import com.zzh.noteflow.comment.biz.enums.CommentLevelEnum;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeleteCommentConsumerTest {

    @Mock
    private CommentDOMapper commentDOMapper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private NoteCountDOMapper noteCountDOMapper;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private DeleteCommentConsumer consumer;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
    }

    @Test
    void onMessage_whenOneLevelCommentDeleted_shouldDeleteChildrenAndDecrementNoteCommentTotal() {
        CommentDO oneLevel = new CommentDO();
        oneLevel.setId(100L);
        oneLevel.setNoteId(999L);
        oneLevel.setLevel(CommentLevelEnum.ONE.getCode());

        String noteTotalKey = RedisKeyConstants.buildNoteCommentTotalKey(999L);
        when(commentDOMapper.deleteByParentId(100L)).thenReturn(3);
        when(redisTemplate.hasKey(noteTotalKey)).thenReturn(true);

        consumer.onMessage(JsonUtils.toJsonString(oneLevel));

        verify(commentDOMapper).deleteByParentId(100L);
        verify(hashOperations).increment(noteTotalKey, RedisKeyConstants.FIELD_COMMENT_TOTAL, -4);
        verify(noteCountDOMapper).updateCommentTotalByNoteId(999L, -4);
    }

    @Test
    void onMessage_whenEarliestTwoLevelCommentDeleted_shouldCascadeRepliesRecomputeFirstReplyAndSendHeatMq() {
        CommentDO twoLevel = new CommentDO();
        twoLevel.setId(201L);
        twoLevel.setParentId(100L);
        twoLevel.setNoteId(999L);
        twoLevel.setLevel(CommentLevelEnum.TWO.getCode());

        // 201 被 202 回复，202 无后续回复
        CommentDO childReply = new CommentDO();
        childReply.setId(202L);
        when(commentDOMapper.selectByReplyCommentId(201L)).thenReturn(childReply);
        when(commentDOMapper.selectByReplyCommentId(202L)).thenReturn(null);
        when(commentDOMapper.deleteByIds(List.of(202L))).thenReturn(1);

        String countCommentKey = RedisKeyConstants.buildCountCommentKey(100L);
        when(redisTemplate.hasKey(countCommentKey)).thenReturn(true);

        CommentDO parentComment = new CommentDO();
        parentComment.setId(100L);
        parentComment.setFirstReplyCommentId(201L);
        when(commentDOMapper.selectByPrimaryKey(100L)).thenReturn(parentComment);

        CommentDO nextEarliest = new CommentDO();
        nextEarliest.setId(205L);
        when(commentDOMapper.selectEarliestByParentId(100L)).thenReturn(nextEarliest);

        consumer.onMessage(JsonUtils.toJsonString(twoLevel));

        verify(commentDOMapper).deleteByIds(List.of(202L));
        verify(hashOperations).increment(countCommentKey, RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, -2);
        verify(commentDOMapper).updateFirstReplyCommentIdByPrimaryKey(205L, 100L);
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COMMENT_HEAT_UPDATE), any(Message.class), any(SendCallback.class));
    }
}
