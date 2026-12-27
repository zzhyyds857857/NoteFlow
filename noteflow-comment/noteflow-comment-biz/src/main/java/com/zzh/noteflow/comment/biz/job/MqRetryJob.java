package com.zzh.noteflow.comment.biz.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.MqSendFailDO;
import com.zzh.noteflow.comment.biz.domain.mapper.MqSendFailDOMapper;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * MQ 发送失败重试定时任务
 * 定时扫表，将发送失败的 MQ 再次发送，成功后物理删除记录
 * <p>
 * 生产级加固：
 * 1. Redis 分布式锁（SET NX EX + Lua 令牌校验释放）保证集群多实例下同一轮次仅一个实例扫表；
 * 2. 失败累计 retryCount，达到上限后标记死信状态（STATUS_DEAD_LETTER）并告警，防止毒丸消息永久阻塞队列。
 *
 * @author zzh
 * @since 2026-05-31
 */
@Component
@Slf4j
public class MqRetryJob {

    /**
     * 分布式锁持有时间（秒），略小于 60s 调度周期，避免异常崩溃后长时间死锁
     */
    private static final long LOCK_EXPIRE_SECONDS = 55L;

    /**
     * 安全释放分布式锁的 Lua 脚本
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;

    static {
        UNLOCK_SCRIPT = new DefaultRedisScript<>();
        UNLOCK_SCRIPT.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/unlock_distributed_lock.lua")));
        UNLOCK_SCRIPT.setResultType(Long.class);
    }

    @Resource
    private MqSendFailDOMapper mqSendFailDOMapper;
    @Resource
    private RocketMQTemplate rocketMQTemplate;
    @Resource
    private RedisTemplate<String, String> redisTemplate;

    /**
     * 单条失败记录最大补偿重试次数，超过后转入死信状态等待人工介入
     */
    @Value("${noteflow.comment.mq-retry.max-attempts:5}")
    private int maxRetryAttempts = 5;

    /** 最近一轮扫表观测到的待重试与死信数量（供 Prometheus 无压抓取，避免抓取直连 DB） */
    private final AtomicLong lastPendingCount = new AtomicLong(0);
    private final AtomicLong deadLetterAccumulatedCount = new AtomicLong(0);
    private MeterRegistry meterRegistry;

    @Autowired(required = false)
    public void bindMeterRegistry(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        if (Objects.nonNull(meterRegistry)) {
            Gauge.builder("noteflow_mq_retry_pending_gauge", lastPendingCount, AtomicLong::get)
                    .description("Pending MQ send fail records observed in last scan")
                    .register(meterRegistry);
            Gauge.builder("noteflow_mq_retry_dead_letter_gauge", deadLetterAccumulatedCount, AtomicLong::get)
                    .description("Dead-letter MQ records accumulated since startup")
                    .register(meterRegistry);
        }
    }

    private void recordRetryResult(String result) {
        if (Objects.nonNull(meterRegistry)) {
            meterRegistry.counter("noteflow_mq_retry_result_total", "result", result).increment();
        }
    }

    /**
     * 每 60 秒扫描一次失败记录表，重试发送
     */
    @Scheduled(fixedDelay = 60000)
    public void retrySendMq() {
        TraceIdContextHolder.runWithTraceId(null, this::doRetrySendMq);
    }

    private void doRetrySendMq() {
        String lockToken = UUID.randomUUID().toString();
        Boolean locked = redisTemplate.opsForValue()
                .setIfAbsent(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY, lockToken, LOCK_EXPIRE_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(locked)) {
            log.info("==> 其他实例正在执行 MQ 发送失败重试定时任务，本次跳过");
            return;
        }

        try {
            log.info("==> 开始执行 MQ 发送失败重试定时任务");

            // 每次最多处理 100 条（仅扫描待重试状态，跳过已熔断的死信记录）
            List<MqSendFailDO> failList = mqSendFailDOMapper.selectList(
                    new LambdaQueryWrapper<MqSendFailDO>()
                            .eq(MqSendFailDO::getStatus, MqSendFailDO.STATUS_PENDING)
                            .orderByAsc(MqSendFailDO::getId)
                            .last("LIMIT 100")
            );

            if (failList == null || failList.isEmpty()) {
                lastPendingCount.set(0);
                log.info("==> 无待重试的 MQ 发送失败记录");
                return;
            }

            lastPendingCount.set(failList.size());
            log.info("==> 本次扫描到 {} 条待重试记录", failList.size());

            for (MqSendFailDO record : failList) {
                try {
                    // 同步发送 MQ
                    rocketMQTemplate.syncSend(record.getTopic(),
                            MessageBuilder.withPayload(record.getBodyJson()).build());
                    // 发送成功，物理删除该记录
                    mqSendFailDOMapper.deleteById(record.getId());
                    recordRetryResult("success");
                    log.info("==> MQ 重试发送成功并删除记录, id: {}, Topic: {}", record.getId(), record.getTopic());
                } catch (Exception e) {
                    int nextRetryCount = (record.getRetryCount() == null ? 0 : record.getRetryCount()) + 1;
                    record.setRetryCount(nextRetryCount);
                    record.setUpdateTime(LocalDateTime.now());

                    if (nextRetryCount >= maxRetryAttempts) {
                        record.setStatus(MqSendFailDO.STATUS_DEAD_LETTER);
                        deadLetterAccumulatedCount.incrementAndGet();
                        recordRetryResult("dead_letter");
                        log.error("==> 【告警】MQ 重试已达最大次数({})，标记为死信待人工介入, id: {}, Topic: {}",
                                maxRetryAttempts, record.getId(), record.getTopic(), e);
                    } else {
                        recordRetryResult("retry");
                        log.error("==> MQ 重试发送失败(第 {}/{} 次), id: {}, Topic: {}, 等待下次重试",
                                nextRetryCount, maxRetryAttempts, record.getId(), record.getTopic(), e);
                    }
                    mqSendFailDOMapper.updateById(record);
                }
            }

            log.info("==> MQ 发送失败重试定时任务执行完毕");
        } finally {
            try {
                redisTemplate.execute(UNLOCK_SCRIPT,
                        Collections.singletonList(RedisKeyConstants.MQ_RETRY_JOB_LOCK_KEY), lockToken);
            } catch (Exception e) {
                log.warn("==> 释放 MQ 重试任务分布式锁异常", e);
            }
        }
    }
}
