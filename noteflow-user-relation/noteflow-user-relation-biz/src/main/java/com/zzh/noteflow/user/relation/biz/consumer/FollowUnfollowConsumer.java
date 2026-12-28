package com.zzh.noteflow.user.relation.biz.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.common.util.concurrent.RateLimiter;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import com.zzh.framework.common.util.DateUtils;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.user.relation.biz.constant.MQConstants;
import com.zzh.noteflow.user.relation.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FansDO;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FollowingDO;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FansDOMapper;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FollowingDOMapper;
import com.zzh.noteflow.user.relation.biz.enums.FollowUnfollowTypeEnum;
import com.zzh.noteflow.user.relation.biz.model.dto.CountFollowUnfollowMqDTO;
import com.zzh.noteflow.user.relation.biz.model.dto.FollowUserMqDTO;
import com.zzh.noteflow.user.relation.biz.model.dto.UnfollowUserMqDTO;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Objects;

/**
 * 关注、取关 MQ 消费者
 *
 * @author zzh
 * @date 2026/5/15
 */
@Component
@RocketMQMessageListener(consumerGroup = "noteflow_group"+MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW, // Group 组
        topic = MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW, // 消费的 Topic 主题
        consumeMode = ConsumeMode.ORDERLY // 设置为顺序消费模式
)
@Slf4j
public class FollowUnfollowConsumer implements RocketMQListener<Message> {
    @Resource
    private TransactionTemplate transactionTemplate;
    @Resource
    private FollowingDOMapper followingDOMapper;
    @Resource
    private FansDOMapper fansDOMapper;
    @Resource
    private RateLimiter rateLimiter;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    @Autowired(required = false)
    private MeterRegistry meterRegistry;


    @Override
    public void onMessage(Message message) {
        String traceId = Objects.nonNull(message) ? message.getUserProperty(GlobalConstants.TRACE_ID_HEADER) : null;
        TraceIdContextHolder.runWithTraceId(traceId, () -> {
            Timer.Sample sample = meterRegistry != null ? Timer.start(meterRegistry) : null;
            try {
                // 流量削峰：通过获取令牌，如果没有令牌可用，将阻塞，直到获得
                rateLimiter.acquire();
                // 消息体
                String bodyJsonStr = new String(message.getBody(), StandardCharsets.UTF_8);
                // 标签
                String tags = message.getTags();

                log.info("==> FollowUnfollowConsumer 消费了消息 {}, tags: {}", bodyJsonStr, tags);

                if (Objects.equals(tags, MQConstants.TAG_FOLLOW)) {
                    handleFollowTagMessage(bodyJsonStr);
                } else if (Objects.equals(tags, MQConstants.TAG_UNFOLLOW)) {
                    handleUnfollowTagMessage(bodyJsonStr);
                }
                recordConsumeMetrics("success", sample);
            } catch (Exception e) {
                recordConsumeMetrics("fail", sample);
                throw e;
            }
        });
    }


    /**
     * 处理关注标签的消息
     *
     * @param bodyJsonStr 消息体
     */
    private void handleFollowTagMessage(String bodyJsonStr) {
        // 将消息体 Json 字符串转为 DTO 对象
        FollowUserMqDTO followUserMqDTO = JsonUtils.parseObject(bodyJsonStr, FollowUserMqDTO.class);

        // 判空
        if (Objects.isNull(followUserMqDTO)) return;

        // 幂等性：通过联合唯一索引保证

        Long userId = followUserMqDTO.getUserId();
        Long followUserId = followUserMqDTO.getFollowUserId();
        LocalDateTime createTime = followUserMqDTO.getCreateTime();

        // 编程式提交事务
        boolean isSuccess = Boolean.TRUE.equals(transactionTemplate.execute(status -> {
            try {
                // 关注成功需往数据库添加两条记录
                // 关注表：一条记录
                int count = followingDOMapper.insert(FollowingDO.builder()
                        .userId(userId)
                        .followingUserId(followUserId)
                        .createTime(createTime)
                        .build());

                // 粉丝表：一条记录
                if (count > 0) {
                    fansDOMapper.insert(FansDO.builder()
                            .userId(followUserId)
                            .fansUserId(userId)
                            .createTime(createTime)
                            .build());
                }
                return count > 0;
            } catch (Exception ex) {
                status.setRollbackOnly(); // 标记事务为回滚
                log.error("", ex);
            }
            return false;
        }));

        log.info("## 数据库添加记录结果：{}", isSuccess);
        // 若数据库操作成功，更新 Redis 中被关注用户的 ZSet 粉丝列表
        if (isSuccess) {
            // Lua 脚本
            DefaultRedisScript<Long> script = new DefaultRedisScript<>();
            script.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/follow_check_and_update_fans_zset.lua")));
            script.setResultType(Long.class);

            // 时间戳
            long timestamp = DateUtils.localDateTime2Timestamp(createTime);

            // 构建被关注用户的粉丝列表 Redis Key
            String fansRedisKey = RedisKeyConstants.buildUserFansKey(followUserId);
            // 执行脚本
            redisTemplate.execute(script, Collections.singletonList(fansRedisKey), userId, timestamp);

            CountFollowUnfollowMqDTO countFollowUnfollowMqDTO = CountFollowUnfollowMqDTO.builder()
                    .userId(userId)
                    .targetUserId(followUserId)
                    .type(FollowUnfollowTypeEnum.FOLLOW.getCode())
                    .build();

            sendMQ(countFollowUnfollowMqDTO);
        }
    }

    private void handleUnfollowTagMessage(String bodyJsonStr) {
        // 将消息体 Json 字符串转为 DTO 对象
        UnfollowUserMqDTO unfollowUserMqDTO = JsonUtils.parseObject(bodyJsonStr, UnfollowUserMqDTO.class);

        // 判空
        if (Objects.isNull(unfollowUserMqDTO)) return;

        Long userId = unfollowUserMqDTO.getUserId();
        Long unfollowUserId = unfollowUserMqDTO.getUnfollowUserId();

        // 编程式提交事务
        boolean isSuccess = Boolean.TRUE.equals(transactionTemplate.execute(status -> {
            try {
                // 取关成功需要删除数据库两条记录
                // 关注表：一条记录
                LambdaQueryWrapper<FollowingDO> wrapper = new LambdaQueryWrapper<>();
                wrapper.eq(FollowingDO::getUserId, userId)
                        .eq(FollowingDO::getFollowingUserId, unfollowUserId);
                int count = followingDOMapper.delete(wrapper);

                // 粉丝表：一条记录
                if (count > 0) {
                    fansDOMapper.delete(new LambdaQueryWrapper<FansDO>()
                            .eq(FansDO::getUserId, unfollowUserId)
                            .eq(FansDO::getFansUserId, userId));
                }
                return count > 0;
            } catch (Exception ex) {
                status.setRollbackOnly(); // 标记事务为回滚
                log.error("", ex);
            }
            return false;
        }));

        // 若数据库删除成功，更新 Redis，将自己从被取关用户的 ZSet 粉丝列表删除，并通知计数服务扣减关注/粉丝数
        if (isSuccess) {
            // 被取关用户的粉丝列表 Redis Key
            String fansRedisKey = RedisKeyConstants.buildUserFansKey(unfollowUserId);
            // 删除指定粉丝
            redisTemplate.opsForZSet().remove(fansRedisKey, userId);

            CountFollowUnfollowMqDTO countFollowUnfollowMqDTO = CountFollowUnfollowMqDTO.builder()
                    .userId(userId)
                    .targetUserId(unfollowUserId)
                    .type(FollowUnfollowTypeEnum.UNFOLLOW.getCode())
                    .build();

            sendMQ(countFollowUnfollowMqDTO);
        }
    }


    private void sendMQ(CountFollowUnfollowMqDTO countFollowUnfollowMqDTO) {
        MessageBuilder<String> builder = MessageBuilder.withPayload(JsonUtils.toJsonString(countFollowUnfollowMqDTO));
        String traceId = TraceIdContextHolder.getTraceId();
        if (StringUtils.isNotBlank(traceId)) {
            builder.setHeader(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
        org.springframework.messaging.Message<String> message = builder.build();

        // 异步发送 MQ 消息
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_FOLLOWING, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【计数服务：关注数】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数服务：关注数】MQ 发送异常: ", throwable);
            }
        });


        // 发送 MQ 通知计数服务：统计粉丝数
        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_FANS, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【计数服务：粉丝数】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数服务：粉丝数】MQ 发送异常: ", throwable);
            }
        });
    }

    private void recordConsumeMetrics(String result, Timer.Sample sample) {
        if (meterRegistry == null) {
            return;
        }
        meterRegistry.counter("noteflow_mq_consume_messages_total",
                "topic", MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW,
                "result", result).increment();
        if (sample != null) {
            sample.stop(meterRegistry.timer("noteflow_mq_consume_duration",
                    "topic", MQConstants.TOPIC_FOLLOW_OR_UNFOLLOW,
                    "result", result));
        }
    }
}
