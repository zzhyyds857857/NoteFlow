package com.zzh.noteflow.user.biz.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zzh.noteflow.user.biz.model.vo.FindUserProfileRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * 用户信息与用户主页本地缓存管理器（Caffeine）
 * <p>
 * 将原 UserServiceImpl 中的静态本地缓存抽离为独立可测组件，避免静态状态污染单测并便于后续扩展监控指标。
 */
@Component
public class UserCacheManager {

    /**
     * 用户信息本地缓存
     */
    private final Cache<Long, FindUserByIdRspVO> userInfoLocalCache = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(1, TimeUnit.HOURS) // 设置缓存条目在写入后 1 小时过期
            .recordStats()
            .build();

    /**
     * 用户主页信息本地缓存
     */
    private final Cache<Long, FindUserProfileRspVO> profileLocalCache = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(5, TimeUnit.MINUTES) // 设置缓存条目在写入后 5 分钟过期
            .recordStats()
            .build();

    @Autowired(required = false)
    public void bindMeterRegistry(MeterRegistry meterRegistry) {
        if (Objects.nonNull(meterRegistry)) {
            CaffeineCacheMetrics.monitor(meterRegistry, userInfoLocalCache, "noteflow_user_info_local");
            CaffeineCacheMetrics.monitor(meterRegistry, profileLocalCache, "noteflow_user_profile_local");
        }
    }

    public FindUserByIdRspVO getUserInfo(Long userId) {
        return userId == null ? null : userInfoLocalCache.getIfPresent(userId);
    }

    public void putUserInfo(Long userId, FindUserByIdRspVO value) {
        if (userId != null && value != null) {
            userInfoLocalCache.put(userId, value);
        }
    }

    public void invalidateUserInfo(Long userId) {
        if (userId != null) {
            userInfoLocalCache.invalidate(userId);
        }
    }

    public FindUserProfileRspVO getUserProfile(Long userId) {
        return userId == null ? null : profileLocalCache.getIfPresent(userId);
    }

    public void putUserProfile(Long userId, FindUserProfileRspVO value) {
        if (userId != null && value != null) {
            profileLocalCache.put(userId, value);
        }
    }

    public void invalidateUserProfile(Long userId) {
        if (userId != null) {
            profileLocalCache.invalidate(userId);
        }
    }

    public void invalidateUser(Long userId) {
        invalidateUserInfo(userId);
        invalidateUserProfile(userId);
    }

    public void clearAll() {
        userInfoLocalCache.invalidateAll();
        profileLocalCache.invalidateAll();
    }
}
