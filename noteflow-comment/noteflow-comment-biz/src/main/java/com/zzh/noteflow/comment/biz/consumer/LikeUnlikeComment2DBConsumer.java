package com.zzh.noteflow.comment.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.google.common.util.concurrent.RateLimiter;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.constant.MQConstants;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentLikeDOMapper;
import com.zzh.noteflow.comment.biz.enums.LikeUnlikeCommentTypeEnum;
import com.zzh.noteflow.comment.biz.model.dto.LikeUnlikeCommentMqDTO;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@Slf4j
public class LikeUnlikeComment2DBConsumer {

    @Value("${rocketmq.name-server}")
    private String namesrvAddr;

    private DefaultMQPushConsumer consumer;

    @Resource
    private CommentLikeDOMapper commentLikeDOMapper;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    // 每秒创建 5000 个令牌
    private RateLimiter rateLimiter = RateLimiter.create(5000);

    @Bean(name = "LikeUnlikeComment2DBConsumer")
    public DefaultMQPushConsumer mqPushConsumer() throws MQClientException {
        // Group 组
        String group = "noteflow_group_" + MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE;

        // 创建一个新的 DefaultMQPushConsumer 实例，并指定消费者的消费组名
        consumer = new DefaultMQPushConsumer(group);

        // 设置 RocketMQ 的 NameServer 地址
        consumer.setNamesrvAddr(namesrvAddr);

        // 订阅指定的主题，并设置主题的订阅规则（"*" 表示订阅所有标签的消息）
        consumer.subscribe(MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE, "*");

        // 设置消费者消费消息的起始位置，如果队列中没有消息，则从最新的消息开始消费。
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_LAST_OFFSET);

        // 设置消息消费模式，这里使用集群模式 (CLUSTERING)
        consumer.setMessageModel(MessageModel.CLUSTERING);

        // 最大重试次数, 以防消息重试过多次仍然没有成功，避免消息卡在消费队列中。
        consumer.setMaxReconsumeTimes(3);
        // 设置每批次消费的最大消息数量，这里设置为 30，表示每次拉取时最多消费 30 条消息。
        consumer.setConsumeMessageBatchMaxSize(30);

        // 注册消息监听器 同一个队列只用单线程串行消费
        consumer.registerMessageListener((MessageListenerOrderly) (msgs, context) -> consumeMessages(msgs));

        // 启动消费者
        consumer.start();
        return consumer;
    }

    /**
     * 批量消费评论点赞/取消点赞消息（抽取为 package-private 便于零依赖单测与指标/TraceId 统一观测）
     */
    ConsumeOrderlyStatus consumeMessages(List<MessageExt> msgs) {
        String traceId = extractTraceId(msgs);
        return TraceIdContextHolder.callWithTraceId(traceId, () -> {
            Timer.Sample sample = meterRegistry != null ? Timer.start(meterRegistry) : null;
            int batchSize = CollUtil.isEmpty(msgs) ? 0 : msgs.size();
            log.info("==> 【评论点赞、取消点赞】本批次消息大小: {}", batchSize);
            try {
                if (batchSize == 0) {
                    recordConsumeMetrics(0, "success", sample);
                    return ConsumeOrderlyStatus.SUCCESS;
                }

                // 令牌桶流控, 以控制数据库能够承受的 QPS
                rateLimiter.acquire();

                // 将批次 Json 消息体转换 DTO 集合
                List<LikeUnlikeCommentMqDTO> likeUnlikeCommentMqDTOS = Lists.newArrayList();
                msgs.forEach(msg -> {
                    String tag = msg.getTags(); // Tag 标签
                    String msgJson = new String(msg.getBody(), StandardCharsets.UTF_8); // 消息体 Json 字符串
                    log.info("==> 【评论点赞、取消点赞】Consumer - Tag: {}, Received message: {}", tag, msgJson);

                    // Json 转 DTO
                    likeUnlikeCommentMqDTOS.add(JsonUtils.parseObject(msgJson, LikeUnlikeCommentMqDTO.class));
                });

                // 合并同用户对同评论的多次操作并按唯一键 (user_id, comment_id) 升序排序
                List<LikeUnlikeCommentMqDTO> finalLikeUnlikeCommentMqDTOS = mergeAndSortOperations(likeUnlikeCommentMqDTOS);

                // 批量操作数据库
                executeBatchSQL(finalLikeUnlikeCommentMqDTOS);

                recordConsumeMetrics(batchSize, "success", sample);
                // 手动 ACK，告诉 RocketMQ 这批次消息消费成功
                return ConsumeOrderlyStatus.SUCCESS;
            } catch (Exception e) {
                recordConsumeMetrics(batchSize, "fail", sample);
                log.error("", e);
                // 这样 RocketMQ 会暂停当前队列的消费一段时间，再重试
                return ConsumeOrderlyStatus.SUSPEND_CURRENT_QUEUE_A_MOMENT;
            }
        });
    }

    /**
     * 合并同批次中同一用户对同一评论的多次操作（保留 createTime 最新态），
     * 并按唯一键 (user_id, comment_id) 升序排序以固定加锁顺序、消除批量写库死锁。
     */
    List<LikeUnlikeCommentMqDTO> mergeAndSortOperations(List<LikeUnlikeCommentMqDTO> likeUnlikeCommentMqDTOS) {
        if (CollUtil.isEmpty(likeUnlikeCommentMqDTOS)) {
            return List.of();
        }
        // 按评论 ID 分组
        Map<Long, List<LikeUnlikeCommentMqDTO>> commentIdAndListMap = likeUnlikeCommentMqDTOS.stream()
                .collect(Collectors.groupingBy(LikeUnlikeCommentMqDTO::getCommentId));

        List<LikeUnlikeCommentMqDTO> finalLikeUnlikeCommentMqDTOS = Lists.newArrayList();
        commentIdAndListMap.forEach((commentId, ops) -> {
            // 优化：若某个用户对某评论多次操作（如点赞 -> 取消点赞 -> 点赞），只保留时间最新的终态
            Map<Long, LikeUnlikeCommentMqDTO> userLastOp = ops.stream()
                    .collect(Collectors.toMap(
                            LikeUnlikeCommentMqDTO::getUserId,
                            Function.identity(),
                            (oldValue, newValue) -> isLater(oldValue, newValue) ? oldValue : newValue
                    ));
            finalLikeUnlikeCommentMqDTOS.addAll(userLastOp.values());
        });

        // 按 uk_user_id_comment_id (user_id, comment_id) 升序固定批量加锁顺序
        finalLikeUnlikeCommentMqDTOS.sort(Comparator.comparing(LikeUnlikeCommentMqDTO::getUserId)
                .thenComparing(LikeUnlikeCommentMqDTO::getCommentId));
        return finalLikeUnlikeCommentMqDTOS;
    }

    private boolean isLater(LikeUnlikeCommentMqDTO a, LikeUnlikeCommentMqDTO b) {
        if (a.getCreateTime() == null) {
            return false;
        }
        if (b.getCreateTime() == null) {
            return true;
        }
        return a.getCreateTime().isAfter(b.getCreateTime());
    }

    /**
     * 批量操作数据库（输入集合已按 (user_id, comment_id) 升序排列）
     */
    private void executeBatchSQL(List<LikeUnlikeCommentMqDTO> values) {
        // 过滤出点赞操作（保持升序）
        List<LikeUnlikeCommentMqDTO> likes = values.stream()
                .filter(op -> Objects.equals(op.getType(), LikeUnlikeCommentTypeEnum.LIKE.getCode()))
                .toList();

        // 过滤出取消点赞操作（保持升序）
        List<LikeUnlikeCommentMqDTO> unlikes = values.stream()
                .filter(op -> Objects.equals(op.getType(), LikeUnlikeCommentTypeEnum.UNLIKE.getCode()))
                .toList();

        // 取消点赞：批量删除
        if (CollUtil.isNotEmpty(unlikes)) {
            commentLikeDOMapper.batchDelete(unlikes);
        }

        // 点赞：批量新增
        if (CollUtil.isNotEmpty(likes)) {
            commentLikeDOMapper.batchInsert(likes);
        }
    }

    private String extractTraceId(List<MessageExt> msgs) {
        if (CollUtil.isEmpty(msgs)) {
            return null;
        }
        for (MessageExt msg : msgs) {
            String tid = msg.getUserProperty(GlobalConstants.TRACE_ID_HEADER);
            if (StringUtils.isNotBlank(tid)) {
                return tid;
            }
        }
        return null;
    }

    private void recordConsumeMetrics(int messageCount, String result, Timer.Sample sample) {
        if (meterRegistry == null) {
            return;
        }
        meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE,
                "result", result).increment(messageCount);
        if (sample != null) {
            sample.stop(meterRegistry.timer("noteflow_mq_consume_duration",
                    "topic", MQConstants.TOPIC_COMMENT_LIKE_OR_UNLIKE,
                    "result", result));
        }
    }

    @PreDestroy
    public void destroy() {
        if (Objects.nonNull(consumer)) {
            try {
                consumer.shutdown();  // 关闭消费者
            } catch (Exception e) {
                log.error("", e);
            }
        }
    }

}
