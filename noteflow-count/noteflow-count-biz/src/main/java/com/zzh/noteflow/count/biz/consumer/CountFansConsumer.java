package com.zzh.noteflow.count.biz.consumer;

import com.github.phantomthief.collection.BufferTrigger;
import com.google.common.collect.Maps;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.biz.constant.MQConstants;
import com.zzh.noteflow.count.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.count.biz.enums.FollowUnfollowTypeEnum;
import com.zzh.noteflow.count.biz.model.dto.CountFollowUnfollowMqDTO;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.zzh.noteflow.count.biz.enums.FollowUnfollowTypeEnum.UNFOLLOW;

@Component
@RocketMQMessageListener(consumerGroup = "noteflow_group_"+ MQConstants.TOPIC_COUNT_FANS,// Group 组,
        topic = MQConstants.TOPIC_COUNT_FANS // 主题 Topic
)
@Slf4j
public class CountFansConsumer implements RocketMQListener<String> {
    @Resource
    private RedisTemplate<String,Object> redisTemplate;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    private BufferTrigger<String> bufferTrigger = BufferTrigger.<String>batchBlocking()//创建阻塞式批处理模式
            .bufferSize(5000)//缓冲区最大容量为 5000 条消息
            .batchSize(1000)//每批处理 1000 条消息时触发消费
            .linger(Duration.ofSeconds(1))//即使未满 1000 条，等待 1 秒后也触发消费
            .setConsumerEx(this::consumeMessage)//设置批量消费方法（方法引用）
            .build();

    @Override
    public void onMessage(String body) {//收到一条消息时 自动调用onMessage
        //将接收到的单条 MQ 消息放入缓冲队列，等待批量处理
        bufferTrigger.enqueue(body);
    }

    @PreDestroy
    public void destroy() {
        try {
            log.info("==> 【用户粉丝数】优雅停机，手动刷出 BufferTrigger 残留缓冲数据...");
            bufferTrigger.manuallyDoTrigger();
        } catch (Exception e) {
            log.error("==> 【用户粉丝数】优雅停机刷盘异常: ", e);
        }
    }

    void consumeMessage(List<String> bodys) {//批量消息体列表
        log.info("==> 聚合消息, size: {}", bodys.size());
        log.info("==> 聚合消息, {}", JsonUtils.toJsonString(bodys));

        // List<String> CountFollowUnfollowMqDTO JSON字符串列表 转 List<CountFollowUnfollowMqDTO>
        List<CountFollowUnfollowMqDTO> countFollowUnfollowMqDTOS = bodys.stream()
                .map(body -> JsonUtils.parseObject(body, CountFollowUnfollowMqDTO.class)).toList();

        // 按目标用户进行分组
        Map<Long, List<CountFollowUnfollowMqDTO>> groupMap = countFollowUnfollowMqDTOS.stream()
                .collect(Collectors.groupingBy(CountFollowUnfollowMqDTO::getTargetUserId));//groupingBy将集合元素按指定条件分组返回map

        // 按组汇总数据，统计出最终的计数
        // key 为目标用户ID, value 为最终操作的计数
        Map<Long, Integer> countMap = Maps.newHashMap();

        for (Map.Entry<Long, List<CountFollowUnfollowMqDTO>> entry : groupMap.entrySet()) {
            List<CountFollowUnfollowMqDTO> list = entry.getValue();
            // 最终的计数值，默认为 0
            int finalCount = 0;
            for (CountFollowUnfollowMqDTO countFollowUnfollowMqDTO : list) {
                // 获取操作类型
                Integer type = countFollowUnfollowMqDTO.getType();

                // 根据操作类型，获取对应枚举
                FollowUnfollowTypeEnum followUnfollowTypeEnum = FollowUnfollowTypeEnum.valueOf(type);

                // 若枚举为空，跳到下一次循环
                if (Objects.isNull(followUnfollowTypeEnum)) continue;
                switch (followUnfollowTypeEnum) {
                    case FOLLOW -> finalCount+=1;// 如果为关注操作，粉丝数 +1
                    case UNFOLLOW -> finalCount-=1;// 如果为取关操作，粉丝数 -1
                }
            }
            // 将分组后统计出的最终计数，存入 countMap 中
            countMap.put(entry.getKey(), finalCount);
        }

        log.info("## 聚合后的计数数据: {}", JsonUtils.toJsonString(countMap));

        // 更新 Redis
        countMap.forEach((k, v)->{
            // Redis Key
            String key = RedisKeyConstants.buildCountUserKey(k);

            // 判断 Redis 中 Hash 是否存在
            Boolean isExists = redisTemplate.hasKey(key);
            // 若存在才会更新
            // (因为缓存设有过期时间，考虑到过期后，缓存会被删除，这里需要判断一下，存在才会去更新，而初始化工作放在查询计数来做)
            if (isExists) {
                redisTemplate.opsForHash().increment(key, RedisKeyConstants.FIELD_FANS_TOTAL, v);
            }
        });
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(countMap)).build();

        rocketMQTemplate.asyncSend(MQConstants.TOPIC_COUNT_FANS_2_DB, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【计数服务：粉丝数入库】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【计数服务：粉丝数入库】MQ 发送异常: ", throwable);
            }
        });
    }

}
