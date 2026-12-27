package com.zzh.noteflow.comment.biz.retry;

import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.MqSendFailDO;
import com.zzh.noteflow.comment.biz.domain.mapper.MqSendFailDOMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.retry.RetryCallback;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 发送 MQ 重试帮助类
 */
@Component
@Slf4j
public class SendMqRetryHelper {
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;
    @Resource
    private RetryTemplate retryTemplate;
    @Resource
    private MqSendFailDOMapper mqSendFailDOMapper;


    /**
     * 异步发送 MQ
     * @param topic
     */
    public void asyncSend(String topic, String body) {
        log.info("==> 开始异步发送 MQ, Topic: {}, Body: {}", topic, body);

        // 构建消息对象设置到消息体中，并透传当前链路 TraceId 到 MQ 消息头
        MessageBuilder<String> builder = MessageBuilder.withPayload(body);
        String traceId = TraceIdContextHolder.getTraceId();
        if (StringUtils.isNotBlank(traceId)) {
            builder.setHeader(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
        Message<String> message = builder.build();

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSend(topic, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【评论发布】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【评论发布】MQ 发送异常: ", throwable);
                handleRetry(topic, message);
            }
        });
    }

    /**
     * 重试处理
     * @param topic
     * @param message
     */
    private void handleRetry(String topic, Message<String> message) {
        // 异步处理
        threadPoolTaskExecutor.submit(() -> {
            try {
                // 通过 retryTemplate 执行重试
                retryTemplate.execute((RetryCallback<Void, RuntimeException>) //传入一个RetryCallback回调接口 给Lambda做类型声明 匹配哪个重载方法
                        retrycontext -> {//方法参数 当前重试的状态信息
                            log.info("==> 开始重试 MQ 发送, 当前重试次数: {}, 时间: {}", retrycontext.getRetryCount() + 1, LocalDateTime.now());
                            // 同步发送 MQ
                            rocketMQTemplate.syncSend(topic, message);
                            return null;
                        });
            } catch (Exception e) {
                // 多次重试失败，进入兜底方案
                fallback(e, topic, message.getPayload());
            }
        });
    }

    /**
     * 兜底方案: 将发送失败的 MQ 写入数据库，之后，通过定时任务扫表，将发送失败的 MQ 再次发送，最终发送成功后，将该记录物理删除
     */
    private void fallback(Exception e, String topic, String bodyJson) {
        log.error("==> 多次发送失败, 进入兜底方案, Topic: {}, bodyJson: {}", topic, bodyJson);

        try {
            LocalDateTime now = LocalDateTime.now();
            MqSendFailDO mqSendFailDO = new MqSendFailDO();
            mqSendFailDO.setTopic(topic);
            mqSendFailDO.setBodyJson(bodyJson);
            mqSendFailDO.setRetryCount(0);
            mqSendFailDO.setStatus(MqSendFailDO.STATUS_PENDING);
            mqSendFailDO.setCreateTime(now);
            mqSendFailDO.setUpdateTime(now);
            mqSendFailDOMapper.insert(mqSendFailDO);
            log.info("==> MQ 发送失败记录已写入数据库, id: {}, Topic: {}", mqSendFailDO.getId(), topic);
        } catch (Exception ex) {
            log.error("==> MQ 发送失败记录写入数据库失败", ex);
        }
    }


}
