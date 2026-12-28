package com.zzh.noteflow.note.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.google.common.collect.Lists;
import com.google.common.util.concurrent.RateLimiter;
import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.AbstractListener;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteLikeDOMapper;
import com.zzh.noteflow.note.biz.model.dto.mq.LikeUnlikeNoteMqDTO;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;

import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.yaml.snakeyaml.Yaml;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Component
public class LikeUnlikeNoteConsumer  {
    @Value("${rocketmq.name-server}")
    private String namesrvAddr;
    @Resource
    private NoteLikeDOMapper noteLikeDOMapper;

    /** 每秒令牌数（配置项，可在 Nacos 动态调整） */
    @Value("${noteflow.note.consumer.rate-limit:5000}")
    private int rateLimit;

    /** 令牌申请粒度：batch=每批 1 个（原始实现）/ per-message=每条 1 个 / off=关闭限流 */
    @Value("${noteflow.note.consumer.rate-limit-mode:per-message}")
    private String rateLimitMode;

    /** 单批最大消费条数 */
    @Value("${noteflow.note.consumer.batch-size:30}")
    private int batchSize;

    /** 拉取间隔（毫秒），0 表示不限制。这是当前消费吞吐的真正瓶颈 */
    @Value("${noteflow.note.consumer.pull-interval:0}")
    private int pullInterval;

    /** Nacos 配置监听参数（随环境动态拼接，避免硬编码 dev 文件名） */
    @Value("${spring.application.name:noteflow-note}")
    private String applicationName;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    @Value("${spring.cloud.nacos.config.file-extension:yaml}")
    private String configFileExtension;

    @Value("${spring.cloud.nacos.config.group:DEFAULT_GROUP}")
    private String configGroup;

    @Resource
    private NacosConfigManager nacosConfigManager;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;

    /** 令牌桶（启动后按配置初始化，可被 Nacos 配置动态 setRate） */
    private volatile RateLimiter rateLimiter;

    private DefaultMQPushConsumer consumer;

    @Bean
    public DefaultMQPushConsumer mqPushConsumer() throws MQClientException {
        // Group 组
        String group = "noteflow_group1_" + MQConstants.TOPIC_LIKE_OR_UNLIKE;

        // 创建一个新的 DefaultMQPushConsumer 实例，并指定消费者的消费组名
        consumer = new DefaultMQPushConsumer(group);

        // 设置 RocketMQ 的 NameServer 地址
        consumer.setNamesrvAddr(namesrvAddr);

        // 订阅指定的主题，并设置主题的订阅规则（"*" 表示订阅所有标签的消息）
        consumer.subscribe(MQConstants.TOPIC_LIKE_OR_UNLIKE, "*");

        // 设置消费者消费消息的起始位置，如果队列中没有消息，则从最新的消息开始消费。
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_LAST_OFFSET);

        // 设置消息消费模式，这里使用集群模式 (CLUSTERING)
        consumer.setMessageModel(MessageModel.CLUSTERING);

        // 最大重试次数, 以防消息重试过多次仍然没有成功，避免消息卡在消费队列中。
        consumer.setMaxReconsumeTimes(3);
        // 设置每批次消费的最大消息数量，这里设置为 30，表示每次拉取时最多消费 30 条消息。
        consumer.setConsumeMessageBatchMaxSize(batchSize);
        // 设置拉取间隔, 单位毫秒
        consumer.setPullInterval(pullInterval);

        // 注册消息监听器
        consumer.registerMessageListener((MessageListenerOrderly) (msgs, context) -> {
            String traceId = extractTraceId(msgs);
            return TraceIdContextHolder.callWithTraceId(traceId, () -> {
                Timer.Sample sample = meterRegistry != null ? Timer.start(meterRegistry) : null;
                log.info("==> 【笔记点赞、取消点赞】本批次消息大小: {}", msgs.size());
                try {
                    // 令牌桶流控, 以控制数据库能够承受的 QPS
                    acquireTokens(msgs.size());

                    // 幂等性: 通过联合唯一索引保证

                    // 消息体 Json 字符串转 DTO
                    List<LikeUnlikeNoteMqDTO> likeUnlikeNoteMqDTOS = Lists.newArrayList();
                    msgs.forEach(msg -> {
                        String msgJson = new String(msg.getBody(), StandardCharsets.UTF_8);
                        log.info("==> Consumer - Received message: {}", msgJson);
                        likeUnlikeNoteMqDTOS.add(JsonUtils.parseObject(msgJson, LikeUnlikeNoteMqDTO.class));
                    });
                    // 1. 内存级操作合并 + 2. 按唯一键排序转 DO（防并发批量 upsert 死锁）
                    List<NoteLikeDO> noteLikeDOS = mergeAndSortOperations(likeUnlikeNoteMqDTOS);

                    // 批量写入数据库
                    if (CollUtil.isNotEmpty(noteLikeDOS)) {
                        // 批量写入
                        noteLikeDOMapper.batchInsertOrUpdate(noteLikeDOS);
                    }

                    recordConsumeMetrics(msgs.size(), "success", sample);
                    // 手动 ACK，告诉 RocketMQ 这批次消息消费成功
                    return ConsumeOrderlyStatus.SUCCESS;
                } catch (Exception e) {
                    recordConsumeMetrics(msgs.size(), "fail", sample);
                    log.error("", e);
                    // 这样 RocketMQ 会暂停当前队列的消费一段时间，再重试
                    return ConsumeOrderlyStatus.SUSPEND_CURRENT_QUEUE_A_MOMENT;
                }
            });
        });

        // 初始化令牌桶（按配置）
        rateLimiter = RateLimiter.create(Math.max(1, rateLimit));
        log.info("## 【点赞消费者】配置：rate-limit={}/s, mode={}, batch-size={}, pull-interval={}ms", rateLimit, rateLimitMode, batchSize, pullInterval);

        // 注册 Nacos 监听：只动态调整令牌数，改完立即生效，无需重启
        registerRateLimitListener();

        // 启动消费者
        consumer.start();
        return consumer;
    }

    /**
     * 1. 内存级操作合并 + 2. 按联合唯一键 (user_id, note_id) 排序转 DO
     */
    List<NoteLikeDO> mergeAndSortOperations(List<LikeUnlikeNoteMqDTO> likeUnlikeNoteMqDTOS) {
        if (CollUtil.isEmpty(likeUnlikeNoteMqDTOS)) {
            return List.of();
        }
        // 按用户 ID 进行分组
        Map<Long, List<LikeUnlikeNoteMqDTO>> groupMap = likeUnlikeNoteMqDTOS.stream()
                .collect(Collectors.groupingBy(LikeUnlikeNoteMqDTO::getUserId));

        // 对每个用户的操作按 noteId 二次分组：同一篇笔记只保留 createTime 最新的一条
        //
        // 注意：这里不能用「偶数次抵消」的写法。批次是 MQ 任意切分的，同一对
        // 点赞/取消很可能落在不同批次里，按批次判断奇偶会把中间状态写进库，
        // 导致最终状态与用户最后一次操作相反（压测中已复现：最后是点赞，库里却是 status=0）。
        // 正确做法是：批次内按 createTime 取最新值，跨批次由顺序消息 + 唯一索引 upsert 保证。
        List<LikeUnlikeNoteMqDTO> finalOperations = groupMap.values().stream()
                .flatMap(userOperations -> userOperations.stream()
                        .collect(Collectors.toMap(
                                LikeUnlikeNoteMqDTO::getNoteId,
                                Function.identity(),
                                (a, b) -> isLater(a, b) ? a : b))
                        .values().stream())
                .toList();

        // DTO 转 DO
        // 关键：按唯一键 (user_id, note_id) 排序后再批量 upsert。
        // 不排序时，多消费线程对唯一索引的加锁顺序不一致，会触发 MySQL 死锁，
        // 消费端返回 SUSPEND_CURRENT_QUEUE_A_MOMENT 挂起重试，吞吐断崖下跌。
        return finalOperations.stream()
                .map(finalOperation ->
                        NoteLikeDO.builder()
                                .userId(finalOperation.getUserId())
                                .noteId(finalOperation.getNoteId())
                                .createTime(finalOperation.getCreateTime())
                                .status(finalOperation.getType())
                                .build())
                .sorted(Comparator.comparing(NoteLikeDO::getUserId)
                        .thenComparing(NoteLikeDO::getNoteId))
                .collect(Collectors.toList());
    }

    /** a 的时间是否晚于 b（createTime 为空时视为最早） */
    private boolean isLater(LikeUnlikeNoteMqDTO a, LikeUnlikeNoteMqDTO b) {
        if (a.getCreateTime() == null) return false;
        if (b.getCreateTime() == null) return true;
        return a.getCreateTime().isAfter(b.getCreateTime());
    }

    /**
     * 按令牌申请粒度获取令牌。
     * batch      - 整批只取 1 个令牌（原始实现，5000/s × 每批30条 ≈ 15万条/s，几乎不限流）
     * per-message- 每条消息 1 个令牌（真实限流到 rate-limit 条/秒）
     * off        - 不限流（对照用）
     */
    private void acquireTokens(int batchMsgSize) {
        if (rateLimiter == null || "off".equalsIgnoreCase(rateLimitMode)) {
            return;
        }
        int permits = "per-message".equalsIgnoreCase(rateLimitMode) ? Math.max(1, batchMsgSize) : 1;
        rateLimiter.acquire(permits);
    }

    /**
     * 监听 Nacos 配置，动态调整限流阈值（Guava RateLimiter 支持运行时 setRate）
     */
    private void registerRateLimitListener() {
        String dataId = resolveRateLimitConfigDataId();
        try {
            ConfigService configService = nacosConfigManager.getConfigService();
            configService.addListener(dataId, configGroup, new AbstractListener() {
                @Override
                public void receiveConfigInfo(String configInfo) {
                    Integer newLimit = parseRateLimit(configInfo);
                    if (newLimit != null && newLimit > 0 && rateLimiter != null) {
                        rateLimiter.setRate(newLimit);
                        log.info("## 【点赞消费者】Nacos 动态调整限流阈值 -> {}/s", newLimit);
                    }
                }
            });
            log.info("## 【点赞消费者】已注册 Nacos 限流配置监听（dataId={}, group={}）", dataId, configGroup);
        } catch (Exception e) {
            log.warn("## 【点赞消费者】注册 Nacos 监听失败，将使用启动时的限流阈值: {}", e.getMessage());
        }
    }

    /** 按当前应用名、激活环境与配置后缀拼装 Nacos DataId */
    String resolveRateLimitConfigDataId() {
        String profile = (activeProfile == null || activeProfile.isBlank()) ? "dev" : activeProfile.split(",")[0].trim();
        String ext = (configFileExtension == null || configFileExtension.isBlank()) ? "yaml" : configFileExtension.trim();
        return String.format("%s-%s.%s", applicationName, profile, ext);
    }

    @SuppressWarnings("unchecked")
    Integer parseRateLimit(String yamlContent) {
        try {
            Map<String, Object> root = new Yaml().load(yamlContent);
            if (root == null) return null;
            Map<String, Object> note = (Map<String, Object>) root.get("noteflow");
            if (note == null) return null;
            note = (Map<String, Object>) note.get("note");
            if (note == null) return null;
            Map<String, Object> consumerCfg = (Map<String, Object>) note.get("consumer");
            if (consumerCfg == null) return null;
            Object v = consumerCfg.get("rate-limit");
            return v == null ? null : Integer.valueOf(String.valueOf(v));
        } catch (Exception e) {
            log.warn("## 解析 Nacos 限流配置失败: {}", e.getMessage());
            return null;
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
                "topic", MQConstants.TOPIC_LIKE_OR_UNLIKE,
                "result", result).increment(messageCount);
        if (sample != null) {
            sample.stop(meterRegistry.timer("noteflow_mq_consume_duration",
                    "topic", MQConstants.TOPIC_LIKE_OR_UNLIKE,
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
