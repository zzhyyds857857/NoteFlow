package com.zzh.noteflow.note.biz.consumer;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.google.common.util.concurrent.RateLimiter;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCollectionDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.model.dto.mq.CollectUnCollectNoteMqDTO;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Objects;

@Component
@RocketMQMessageListener(consumerGroup = "noteflow_group_" + MQConstants.TOPIC_COLLECT_OR_UN_COLLECT, // Group 组
        topic = MQConstants.TOPIC_COLLECT_OR_UN_COLLECT, // 消费的主题 Topic
        consumeMode = ConsumeMode.ORDERLY // 设置为顺序消费模式
)
@Slf4j
public class CollectUnCollectNoteConsumer implements RocketMQListener<Message> {
    @Resource
    private NoteCollectionDOMapper noteCollectionDOMapper;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    private RateLimiter rateLimiter = RateLimiter.create(500);

    @Override
    public void onMessage(Message message) {
        String traceId = Objects.nonNull(message) ? message.getUserProperty(GlobalConstants.TRACE_ID_HEADER) : null;
        TraceIdContextHolder.runWithTraceId(traceId, () -> {
            Timer.Sample sample = meterRegistry != null ? Timer.start(meterRegistry) : null;
            try {
                // 流量削峰：通过获取令牌，如果没有令牌可用，将阻塞，直到获得
                rateLimiter.acquire();

                // 幂等性: 通过联合唯一索引保证

                // 消息体
                String bodyJsonStr = new String(message.getBody(), StandardCharsets.UTF_8);
                // 标签
                String tags = message.getTags();

                log.info("==> CollectUnCollectNoteConsumer 消费了消息 {}, tags: {}", bodyJsonStr, tags);

                // 根据 MQ 标签，判断操作类型
                if (Objects.equals(tags, MQConstants.TAG_COLLECT)) { // 收藏笔记
                    handleCollectNoteTagMessage(bodyJsonStr);
                } else if (Objects.equals(tags, MQConstants.TAG_UN_COLLECT)) { // 取消收藏笔记
                    handleUnCollectNoteTagMessage(bodyJsonStr);
                }
                recordConsumeMetrics("success", sample);
            } catch (Exception e) {
                recordConsumeMetrics("fail", sample);
                throw e;
            }
        });
    }

    /**
     * 笔记收藏
     * @param bodyJsonStr
     */
    private void handleCollectNoteTagMessage(String bodyJsonStr) {
        CollectUnCollectNoteMqDTO collectUnCollectNoteMqDTO = JsonUtils.parseObject(bodyJsonStr, CollectUnCollectNoteMqDTO.class);
        if (Objects.isNull(collectUnCollectNoteMqDTO)) return;

        // 用户ID
        Long userId = collectUnCollectNoteMqDTO.getUserId();
        // 收藏的笔记ID
        Long noteId = collectUnCollectNoteMqDTO.getNoteId();
        // 操作类型
        Integer type = collectUnCollectNoteMqDTO.getType();
        // 收藏时间
        LocalDateTime createTime = collectUnCollectNoteMqDTO.getCreateTime();

        // 构建 DO 对象
        NoteCollectionDO noteCollectionDO = NoteCollectionDO.builder()
                .userId(userId)
                .noteId(noteId)
                .createTime(createTime)
                .status(type)
                .build();

        // 添加或更新笔记收藏记录
        int count = noteCollectionDOMapper.insertOrUpdate(noteCollectionDO);

        if (count == 0) return;

        org.springframework.messaging.Message<String> message = buildTracedMqMessage(bodyJsonStr);
        // 异步发送 MQ 消息
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_NOTE_COLLECT, message, new SendCallback() {

            @Override
            public void onSuccess(org.apache.rocketmq.client.producer.SendResult sendResult) {
                log.info("==> 【计数: 笔记收藏】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数: 笔记收藏】MQ 发送异常: ", throwable);
            }
        });

    }

    /**
     * 笔记取消收藏
     * @param bodyJsonStr
     */
    private void handleUnCollectNoteTagMessage(String bodyJsonStr) {
        // 消息体 JSON 字符串转 DTO
        CollectUnCollectNoteMqDTO unCollectNoteMqDTO = JsonUtils.parseObject(bodyJsonStr, CollectUnCollectNoteMqDTO.class);

        if (Objects.isNull(unCollectNoteMqDTO)) return;

        // 用户ID
        Long userId = unCollectNoteMqDTO.getUserId();
        // 收藏的笔记ID
        Long noteId = unCollectNoteMqDTO.getNoteId();
        // 操作类型
        Integer type = unCollectNoteMqDTO.getType();
        // 收藏时间
        LocalDateTime createTime = unCollectNoteMqDTO.getCreateTime();

        LambdaUpdateWrapper<NoteCollectionDO> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.set(NoteCollectionDO::getStatus, type)
                .set(NoteCollectionDO::getCreateTime, createTime)
                .eq(NoteCollectionDO::getUserId, userId)
                .eq(NoteCollectionDO::getNoteId, noteId)
                .eq(NoteCollectionDO::getStatus, 1);
        // 取消收藏：记录更新
        int count = noteCollectionDOMapper.update(null, updateWrapper);

        if (count == 0) return;

        // 发送计数 MQ
        org.springframework.messaging.Message<String> message = buildTracedMqMessage(JsonUtils.toJsonString(unCollectNoteMqDTO));
        // 异步发送 MQ 消息
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_NOTE_COLLECT, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【计数: 笔记取消收藏】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数: 笔记取消收藏】MQ 发送异常: ", throwable);
            }
        });
    }

    private org.springframework.messaging.Message<String> buildTracedMqMessage(String payload) {
        MessageBuilder<String> builder = MessageBuilder.withPayload(payload);
        String traceId = TraceIdContextHolder.getTraceId();
        if (StringUtils.isNotBlank(traceId)) {
            builder.setHeader(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
        return builder.build();
    }

    private void recordConsumeMetrics(String result, Timer.Sample sample) {
        if (meterRegistry == null) {
            return;
        }
        meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                "result", result).increment();
        if (sample != null) {
            sample.stop(meterRegistry.timer("noteflow_mq_consume_duration",
                    "topic", MQConstants.TOPIC_COLLECT_OR_UN_COLLECT,
                    "result", result));
        }
    }
}
