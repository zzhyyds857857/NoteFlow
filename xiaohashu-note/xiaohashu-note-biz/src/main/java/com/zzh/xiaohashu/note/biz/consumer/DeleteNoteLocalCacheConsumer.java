package com.zzh.xiaohashu.note.biz.consumer;

import com.zzh.xiaohashu.note.biz.constant.MQConstants;
import com.zzh.xiaohashu.note.biz.service.NoteService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * 删除本地笔记缓存
 *
 * @author zzh
 * @date 2021/12/28
 */
@Component
@Slf4j
@RocketMQMessageListener(consumerGroup = "xiaohashu_group"+MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, // 使用消费者组来区分不同的消息订阅者 消息谁来处理
        topic = MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, // 消费的主题Topic 消息是什么
        messageModel = MessageModel.BROADCASTING) // 广播模式 所有的消费者都会接收到所有发布到主题的消息
public class DeleteNoteLocalCacheConsumer implements RocketMQListener<String> {
    @Resource
    private NoteService noteService;

    //当接收到消息时，此方法会被调用
    @Override
    public void onMessage(String body) {
        Long noteId = Long.valueOf(body);
        log.info("## 消费者消费成功, noteId: {}", noteId);
        noteService.deleteNoteLocalCache(noteId);
    }
}
