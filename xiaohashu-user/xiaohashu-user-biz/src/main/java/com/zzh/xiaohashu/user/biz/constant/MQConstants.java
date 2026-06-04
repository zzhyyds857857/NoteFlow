package com.zzh.xiaohashu.user.biz.constant;

/**
 * @author zzh
 * @description MQ 常量
 * @date 2021/3/10 10:01
 */
public interface MQConstants {

    /**
     * Topic 主题：延迟双删 Redis 用户缓存
     */
    String TOPIC_DELAY_DELETE_USER_REDIS_CACHE = "DelayDeleteUserRedisCacheTopic";
}
