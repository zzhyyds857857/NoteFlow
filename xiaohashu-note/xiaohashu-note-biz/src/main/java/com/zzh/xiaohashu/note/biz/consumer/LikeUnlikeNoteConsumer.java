package com.zzh.xiaohashu.note.biz.consumer;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.google.common.collect.Lists;
import com.google.common.util.concurrent.RateLimiter;
import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.AbstractListener;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.xiaohashu.note.biz.constant.MQConstants;
import com.zzh.xiaohashu.note.biz.domain.dataobject.NoteLikeDO;
import com.zzh.xiaohashu.note.biz.domain.mapper.NoteLikeDOMapper;
import com.zzh.xiaohashu.note.biz.model.dto.mq.LikeUnlikeNoteMqDTO;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.ConsumeOrderlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerOrderly;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.Message;

import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.yaml.snakeyaml.Yaml;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
    @Value("${xiaohashu.note.consumer.rate-limit:5000}")
    private int rateLimit;

    /** 令牌申请粒度：batch=每批 1 个（教程现状）/ per-message=每条 1 个 / off=关闭限流 */
    @Value("${xiaohashu.note.consumer.rate-limit-mode:batch}")
    private String rateLimitMode;

    /** 单批最大消费条数 */
    @Value("${xiaohashu.note.consumer.batch-size:30}")
    private int batchSize;

    /** 拉取间隔（毫秒），0 表示不限制。这是当前消费吞吐的真正瓶颈 */
    @Value("${xiaohashu.note.consumer.pull-interval:1000}")
    private int pullInterval;

    @Resource
    private NacosConfigManager nacosConfigManager;

    /** 令牌桶（启动后按配置初始化，可被 Nacos 配置动态 setRate） */
    private volatile RateLimiter rateLimiter;

    private DefaultMQPushConsumer consumer;

    @Bean
    public DefaultMQPushConsumer mqPushConsumer() throws MQClientException {
        // Group 组
        String group = "xiaohashu_group1_" + MQConstants.TOPIC_LIKE_OR_UNLIKE;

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
            log.info("==> 【笔记点赞、取消点赞】本批次消息大小: {}", msgs.size());
            try {
                // 令牌桶流控, 以控制数据库能够承受的 QPS
                acquireTokens(msgs.size());

                // 幂等性: 通过联合唯一索引保证

                // 消息体 Json 字符串转 DTO
                List<LikeUnlikeNoteMqDTO> likeUnlikeNoteMqDTOS = Lists.newArrayList();
                msgs.forEach(msg -> {
                    String msgJson = new String(msg.getBody());
                    log.info("==> Consumer - Received message: {}", msgJson);
                    likeUnlikeNoteMqDTOS.add(JsonUtils.parseObject(msgJson, LikeUnlikeNoteMqDTO.class));
                });
                // 1. 内存级操作合并
                // 按用户 ID 进行分组
                Map<Long, List<LikeUnlikeNoteMqDTO>> groupMap = likeUnlikeNoteMqDTOS.stream()
                        .collect(Collectors.groupingBy(LikeUnlikeNoteMqDTO::getUserId));

                // 对每个用户的操作按 noteId 二次分组，并过滤合并
                List<LikeUnlikeNoteMqDTO> finalOperations = groupMap.values().stream()//拿到每个用户的所有操作List
                        .flatMap(userOperations -> {//接收：同一个用户的所有操作List 内部处理完 返回最终有效List
                            // 按 noteId 分组
                            Map<Long, List<LikeUnlikeNoteMqDTO>> noteGroupMap = userOperations.stream().collect(Collectors.groupingBy(LikeUnlikeNoteMqDTO::getNoteId));

                            return noteGroupMap.entrySet().stream()//处理完数据后 给 flatMap 返回一个流
                                    .filter(entry -> {
                                        // 获取同一个笔记的所有操作List
                                        List<LikeUnlikeNoteMqDTO> operations = entry.getValue();
                                        int size = operations.size();
                                        // 根据奇偶性判断是否需要处理
                                        if (size % 2 == 0) {
                                            // 偶数次操作：最终状态抵消，无需写入
                                            return false;//过滤条件 不保留直接丢掉
                                        } else {
                                            // 奇数次操作：保留最后一次操作
                                            return true;//保留
                                        }
                                    }).map(entry -> {
                                        List<LikeUnlikeNoteMqDTO> ops = entry.getValue();
                                        return ops.get(ops.size() - 1);//返回最后一条 DTO 记录
                                    });
                        }).toList();

                // 2. 批量写入数据库
                if(CollUtil.isNotEmpty(finalOperations)){
                    // DTO 转 DO
                    // 关键：按唯一键 (user_id, note_id) 排序后再批量 upsert。
                    // 不排序时，多消费线程对唯一索引的加锁顺序不一致，会触发 MySQL 死锁，
                    // 消费端返回 SUSPEND_CURRENT_QUEUE_A_MOMENT 挂起重试，吞吐断崖下跌。
                    List<NoteLikeDO> noteLikeDOS = finalOperations.stream()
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

                    // 批量写入
                    noteLikeDOMapper.batchInsertOrUpdate(noteLikeDOS);
                }


                // 手动 ACK，告诉 RocketMQ 这批次消息消费成功
                return ConsumeOrderlyStatus.SUCCESS;
            } catch (Exception e) {
                log.error("", e);
                // 这样 RocketMQ 会暂停当前队列的消费一段时间，再重试
                return ConsumeOrderlyStatus.SUSPEND_CURRENT_QUEUE_A_MOMENT;
            }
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
     * 按令牌申请粒度获取令牌。
     * batch      - 整批只取 1 个令牌（教程原逻辑，5000/s × 每批30条 ≈ 15万条/s，几乎不限流）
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
        try {
            ConfigService configService = nacosConfigManager.getConfigService();
            configService.addListener("xiaohashu-note-dev.yaml", "DEFAULT_GROUP", new AbstractListener() {
                @Override
                public void receiveConfigInfo(String configInfo) {
                    Integer newLimit = parseRateLimit(configInfo);
                    if (newLimit != null && newLimit > 0 && rateLimiter != null) {
                        rateLimiter.setRate(newLimit);
                        log.info("## 【点赞消费者】Nacos 动态调整限流阈值 -> {}/s", newLimit);
                    }
                }
            });
            log.info("## 【点赞消费者】已注册 Nacos 限流配置监听（xiaohashu-note-dev.yaml）");
        } catch (Exception e) {
            log.warn("## 【点赞消费者】注册 Nacos 监听失败，将使用启动时的限流阈值: {}", e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private Integer parseRateLimit(String yamlContent) {
        try {
            Map<String, Object> root = new Yaml().load(yamlContent);
            if (root == null) return null;
            Map<String, Object> note = (Map<String, Object>) root.get("xiaohashu");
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
