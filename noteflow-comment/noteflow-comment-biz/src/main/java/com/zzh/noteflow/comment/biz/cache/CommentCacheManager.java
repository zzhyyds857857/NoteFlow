package com.zzh.noteflow.comment.biz.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * 评论详情本地缓存管理器（Caffeine）
 * <p>
 * 将原 CommentServiceImpl 中的静态本地缓存抽离为独立可测组件，便于评论查询/删除/消费者复用与单测隔离。
 */
@Component
public class CommentCacheManager {

    /**
     * 评论详情本地缓存
     */
    private final Cache<Long, String> localCache = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(1, TimeUnit.HOURS) // 设置缓存条目在写入后 1 小时过期
            .recordStats()
            .build();

    @Autowired(required = false)
    public void bindMeterRegistry(MeterRegistry meterRegistry) {
        if (Objects.nonNull(meterRegistry)) {
            CaffeineCacheMetrics.monitor(meterRegistry, localCache, "noteflow_comment_detail_local");
        }
    }

    public String getIfPresent(Long commentId) {
        return commentId == null ? null : localCache.getIfPresent(commentId);
    }

    public Map<Long, String> getAllPresent(Iterable<Long> commentIds) {
        return localCache.getAllPresent(commentIds);
    }

    public void put(Long commentId, String detailJson) {
        if (commentId != null && detailJson != null) {
            localCache.put(commentId, detailJson);
        }
    }

    public void putAll(Map<Long, String> data) {
        if (data != null && !data.isEmpty()) {
            localCache.putAll(data);
        }
    }

    public void invalidate(Long commentId) {
        if (commentId != null) {
            localCache.invalidate(commentId);
        }
    }

    public void clearAll() {
        localCache.invalidateAll();
    }
}
