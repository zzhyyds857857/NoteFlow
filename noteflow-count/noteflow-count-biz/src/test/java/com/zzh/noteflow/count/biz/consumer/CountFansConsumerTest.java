package com.zzh.noteflow.count.biz.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.biz.constant.MQConstants;
import com.zzh.noteflow.count.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.count.biz.enums.FollowUnfollowTypeEnum;
import com.zzh.noteflow.count.biz.model.dto.CountFollowUnfollowMqDTO;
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

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CountFansConsumerTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private CountFansConsumer consumer;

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
    void consumeMessage_shouldAggregateFansDeltaUpdateExistingRedisAndSendDbMq() throws Exception {
        // 目标用户 500：关注 2 次、取关 1 次 -> +1；目标用户 600：取关 1 次 -> -1
        List<String> batch = List.of(
                JsonUtils.toJsonString(CountFollowUnfollowMqDTO.builder()
                        .userId(1L).targetUserId(500L).type(FollowUnfollowTypeEnum.FOLLOW.getCode()).build()),
                JsonUtils.toJsonString(CountFollowUnfollowMqDTO.builder()
                        .userId(2L).targetUserId(500L).type(FollowUnfollowTypeEnum.FOLLOW.getCode()).build()),
                JsonUtils.toJsonString(CountFollowUnfollowMqDTO.builder()
                        .userId(1L).targetUserId(500L).type(FollowUnfollowTypeEnum.UNFOLLOW.getCode()).build()),
                JsonUtils.toJsonString(CountFollowUnfollowMqDTO.builder()
                        .userId(3L).targetUserId(600L).type(FollowUnfollowTypeEnum.UNFOLLOW.getCode()).build())
        );

        String u500Key = RedisKeyConstants.buildCountUserKey(500L);
        String u600Key = RedisKeyConstants.buildCountUserKey(600L);
        when(redisTemplate.hasKey(u500Key)).thenReturn(true);
        when(redisTemplate.hasKey(u600Key)).thenReturn(false);

        consumer.consumeMessage(batch);

        verify(hashOperations).increment(u500Key, RedisKeyConstants.FIELD_FANS_TOTAL, 1);
        verify(hashOperations, never()).increment(eq(u600Key), any(), anyLong());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Message<String>> msgCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rocketMQTemplate).asyncSend(eq(MQConstants.TOPIC_COUNT_FANS_2_DB), msgCaptor.capture(), any(SendCallback.class));

        Map<Long, Integer> payload = JsonUtils.parseMap(msgCaptor.getValue().getPayload(), Long.class, Integer.class);
        assertEquals(1, payload.get(500L));
        assertEquals(-1, payload.get(600L));
    }
}
