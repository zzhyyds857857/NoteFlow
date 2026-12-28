package com.zzh.noteflow.note.biz.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.convert.NoteConvert;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteDOMapper;
import com.zzh.noteflow.note.biz.enums.NoteOperateEnum;
import com.zzh.noteflow.note.biz.model.dto.PublishNoteDTO;
import com.zzh.noteflow.note.biz.model.dto.mq.NoteOperateMqDTO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.annotation.RocketMQTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionState;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import java.nio.charset.StandardCharsets;

/**
 * @author zzh
 * @description 笔记发布事务监听器（生产者端）
 * @date 2022/3/18 10:04
 */
@RocketMQTransactionListener
@Slf4j
public class PublishNote2DBLocalTransactionListener implements RocketMQLocalTransactionListener {//发送事务消息时自动调用
    @Resource
    private RedisTemplate<String, String> redisTemplate;
    @Resource
    private NoteDOMapper noteDOMapper;
    @Resource
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 执行本地事务
     * @param msg
     * @param arg
     * @return
     */
    @Override
    public RocketMQLocalTransactionState executeLocalTransaction(Message msg, Object arg) {
        // 1. 解析消息内容
        String payload = new String((byte[]) msg.getPayload(), StandardCharsets.UTF_8);
        log.info("## 事务消息: 开始执行本地事务：{}", payload);

        // 消息体 Json 转 DTO
        PublishNoteDTO publishNoteDTO = JsonUtils.parseObject(payload, PublishNoteDTO.class);

        Long noteId = publishNoteDTO.getId();
        Long creatorId = publishNoteDTO.getCreatorId();

        // 删除个人主页 - 已发布笔记列表缓存
        // 缓存一致性策略说明：当前统一采用“删缓存 + 延迟双删”避免原地改写缓存带来的并发覆盖复杂度；
        // 若后续大 V 发文引发高频回源抖动，可按粉丝量级阈值演进为原地增量更新首页列表缓存。
        String publishedNoteListRedisKey = RedisKeyConstants.buildPublishedNoteListKey(creatorId);
        redisTemplate.delete(publishedNoteListRedisKey);

        // 2. 执行本地事务（如数据库操作）
        try {
            // DTO 转 DO
            NoteDO noteDO = NoteConvert.INSTANCE.convertDTO2DO(publishNoteDTO);

            // 笔记元数据写库
            noteDOMapper.insert(noteDO);
        } catch (Exception e) {
            log.error("## 笔记元数据存储失败: ", e);
            return RocketMQLocalTransactionState.ROLLBACK; // 回滚事务消息
        }

        // 延迟双删：发送延迟消息
        sendDelayDeleteRedisPublishedNoteListCacheMQ(creatorId);

        // 发送 MQ
        // 构建消息体 DTO
        NoteOperateMqDTO noteOperateMqDTO = NoteOperateMqDTO.builder()
                .creatorId(creatorId)
                .noteId(noteId)
                .type(NoteOperateEnum.PUBLISH.getCode()) // 发布笔记
                .build();

        // 构建消息对象，并将 DTO 转成 Json 字符串设置到消息体中
        Message<String> message = MessageBuilder.withPayload(JsonUtils.toJsonString(noteOperateMqDTO))
                .build();

        // 通过冒号连接, 可让 MQ 发送给主题 Topic 时，携带上标签 Tag
        String destination = MQConstants.TOPIC_NOTE_OPERATE + ":" + MQConstants.TAG_NOTE_PUBLISH;

        // 异步发送 MQ 消息，提升接口响应速度
        rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {
                log.info("==> 【笔记发布】MQ 发送成功，SendResult: {}", sendResult);
            }

            @Override
            public void onException(Throwable throwable) {
                log.error("==> 【笔记发布】MQ 发送异常: ", throwable);
            }
        });


        // 3. 返回事务状态
        return RocketMQLocalTransactionState.COMMIT;
    }

    private void sendDelayDeleteRedisPublishedNoteListCacheMQ(Long userId) {
        Message<String> message = MessageBuilder.withPayload(String.valueOf(userId))
                .build();

        rocketMQTemplate.asyncSend(MQConstants.TOPIC_DELAY_DELETE_PUBLISHED_NOTE_LIST_REDIS_CACHE, message,
                new SendCallback() {
                    @Override
                    public void onSuccess(SendResult sendResult) {
                        log.info("## 延时删除 Redis 已发布笔记列表缓存消息发送成功...");
                    }

                    @Override
                    public void onException(Throwable e) {
                        log.error("## 延时删除 Redis 已发布笔记列表缓存消息发送失败...", e);
                    }
                },
                3000, // 超时时间
                1 // 延迟级别，1 表示延时 1s
        );
    }

    /**
     * 事务状态回查（由 Broker 主动调用）回查本地事务的执行状态
     * @param msg
     * @return
     */
    @Override
    public RocketMQLocalTransactionState checkLocalTransaction(Message msg) {
        // 1. 解析消息内容
        String payload = new String((byte[]) msg.getPayload(), StandardCharsets.UTF_8);
        log.info("## 事务消息: 开始事务回查：{}", payload);

        // 消息体 Json 转 DTO
        PublishNoteDTO publishNoteDTO = JsonUtils.parseObject(payload, PublishNoteDTO.class);

        Long noteId = publishNoteDTO.getId();

        // 2. 检查本地事务状态（若记录存在，说明本地事务执行成功了；否则执行失败）
        LambdaQueryWrapper<NoteDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(NoteDO::getId, noteId);
        Long count = noteDOMapper.selectCount(queryWrapper);


        // 3. 返回最终状态
        return count == 1 ? RocketMQLocalTransactionState.COMMIT : RocketMQLocalTransactionState.ROLLBACK;
    }
}
