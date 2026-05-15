package com.zzh.xiaohashu.note.biz.constant;

/**
 * @author zzh
 * @date 2021/3/31 10:01
 * @Description: MQ常量 这是什么事件（定Topic）
 */
public interface MQConstants {

    /**
     * Topic 主题：删除笔记本地缓存
     */
    String TOPIC_DELETE_NOTE_LOCAL_CACHE = "DeleteNoteLocalCacheTopic";

    /**
     * Topic 主题：延迟双删 Redis 笔记缓存
     */
    String TOPIC_DELAY_DELETE_NOTE_REDIS_CACHE = "DelayDeleteNoteRedisCacheTopic";

}