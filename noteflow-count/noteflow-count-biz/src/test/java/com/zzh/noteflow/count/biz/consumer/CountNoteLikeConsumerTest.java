package com.zzh.noteflow.count.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.biz.constant.MQConstants;
import com.zzh.noteflow.count.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.count.biz.enums.LikeUnlikeNoteTypeEnum;
import com.zzh.noteflow.count.biz.model.dto.AggregationCountLikeUnlikeNoteMqDTO;
import com.zzh.noteflow.count.biz.model.dto.CountLikeUnlikeNoteMqDTO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CountNoteLikeConsumer BufferTrigger 聚合逻辑零依赖单元测试：
 * 1. 同笔记点赞/取消点赞聚合为净增量，多笔记分组统计互不干扰；
 * 2. Redis 计数 Hash 存在时递增，不存在时跳过更新；
 * 3. 发送批量落库 MQ 并透传 TraceId、记录 Micrometer 消费速率指标。
 */
@ExtendWith(MockitoExtension.class)
class CountNoteLikeConsumerTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private CountNoteLikeConsumer consumer;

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
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
    }

    @Test
    void consumeMessage_shouldAggregateNetDeltaUpdateExistingRedisAndSendDbMq() throws Exception {
        // 笔记 101（作者 10）：点赞 2 次、取消 1 次 -> 净增量 +1
        // 笔记 102（作者 20）：取消 1 次 -> 净增量 -1
        List<String> batch = List.of(
                JsonUtils.toJsonString(CountLikeUnlikeNoteMqDTO.builder()
                        .userId(1L).noteId(101L).noteCreatorId(10L).type(LikeUnlikeNoteTypeEnum.LIKE.getCode()).build()),
                JsonUtils.toJsonString(CountLikeUnlikeNoteMqDTO.builder()
                        .userId(2L).noteId(101L).noteCreatorId(10L).type(LikeUnlikeNoteTypeEnum.LIKE.getCode()).build()),
                JsonUtils.toJsonString(CountLikeUnlikeNoteMqDTO.builder()
                        .userId(1L).noteId(101L).noteCreatorId(10L).type(LikeUnlikeNoteTypeEnum.UNLIKE.getCode()).build()),
                JsonUtils.toJsonString(CountLikeUnlikeNoteMqDTO.builder()
                        .userId(3L).noteId(102L).noteCreatorId(20L).type(LikeUnlikeNoteTypeEnum.UNLIKE.getCode()).build())
        );

        String note101Key = RedisKeyConstants.buildCountNoteKey(101L);
        String user10Key = RedisKeyConstants.buildCountUserKey(10L);
        String note102Key = RedisKeyConstants.buildCountNoteKey(102L);
        String user20Key = RedisKeyConstants.buildCountUserKey(20L);

        when(redisTemplate.hasKey(note101Key)).thenReturn(true);
        when(redisTemplate.hasKey(user10Key)).thenReturn(true);
        when(redisTemplate.hasKey(note102Key)).thenReturn(false);
        when(redisTemplate.hasKey(user20Key)).thenReturn(false);

        consumer.consumeMessage(batch);

        // 存在 Key 的笔记 101 与作者 10 递增 +1；不存在 Key 的 102 / 20 不写 Redis
        verify(hashOperations).increment(note101Key, RedisKeyConstants.FIELD_LIKE_TOTAL, 1);
        verify(hashOperations).increment(user10Key, RedisKeyConstants.FIELD_LIKE_TOTAL, 1);
        verify(hashOperations, never()).increment(eq(note102Key), any(), anyLong());
        verify(hashOperations, never()).increment(eq(user20Key), any(), anyLong());

        // 校验落库 MQ 消息载荷与 TraceId Header
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Message<String>> msgCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_NOTE_LIKE_2_DB), msgCaptor.capture(), any(SendCallback.class));

        Message<String> sentMsg = msgCaptor.getValue();
        assertNotNull(sentMsg.getHeaders().get(GlobalConstants.TRACE_ID_HEADER));
        List<AggregationCountLikeUnlikeNoteMqDTO> aggList =
                JsonUtils.parseList(sentMsg.getPayload(), AggregationCountLikeUnlikeNoteMqDTO.class);
        Map<Long, Integer> deltaByNote = aggList.stream()
                .collect(Collectors.toMap(AggregationCountLikeUnlikeNoteMqDTO::getNoteId, AggregationCountLikeUnlikeNoteMqDTO::getCount));
        assertEquals(1, deltaByNote.get(101L));
        assertEquals(-1, deltaByNote.get(102L));

        // 校验 Micrometer 消费指标递增 4 条
        assertEquals(4.0, meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_LIKE_OR_UNLIKE, "result", "success").count());
    }
}
