package com.zzh.noteflow.note.biz.cache;

import cn.hutool.core.util.RandomUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 笔记详情两级缓存管理器（Caffeine L1 + Redis L2）
 * <p>
 * 负责热点笔记详情的多级缓存读取、空值防穿透、本地 SingleFlight + Redis 互斥锁防击穿与缓存失效。
 */
@Component
@Slf4j
public class NoteDetailCacheManager {

    /**
     * 防止缓存穿透的空值占位符
     */
    public static final String NULL_CACHE_VALUE = "null";

    /**
     * 缓存模式开关（压测用，配置项：noteflow.note.cache-mode）
     * none   - 不读不写缓存，每次请求都走数据库        （A 组：基准）
     * redis  - 只走 Redis，本地缓存不参与              （B 组：分布式缓存）
     * level2 - Caffeine + Redis 两级缓存（默认）      （C 组：两级缓存）
     */
    public static final String CACHE_MODE_NONE = "none";
    public static final String CACHE_MODE_REDIS = "redis";
    public static final String CACHE_MODE_LEVEL2 = "level2";

    /**
     * 分布式互斥锁过期时间（秒）与未抢到锁时的退避重试参数
     */
    private static final long LOCK_EXPIRE_SECONDS = 10L;
    private static final int LOCK_RETRY_TIMES = 3;
    private static final long LOCK_RETRY_SLEEP_MS = 50L;

    /**
     * 安全释放分布式锁的 Lua 脚本
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;

    static {
        UNLOCK_SCRIPT = new DefaultRedisScript<>();
        UNLOCK_SCRIPT.setScriptSource(new ResourceScriptSource(new ClassPathResource("/lua/unlock_distributed_lock.lua")));
        UNLOCK_SCRIPT.setResultType(Long.class);
    }

    /**
     * 笔记详情本地缓存（开启统计以暴露 Micrometer / Prometheus 命中率指标）
     */
    private final Cache<Long, String> localCache = Caffeine.newBuilder()
            .initialCapacity(10000) // 设置初始容量为 10000 个条目
            .maximumSize(10000) // 设置缓存的最大容量为 10000 个条目
            .expireAfterWrite(1, TimeUnit.HOURS) // 设置缓存条目在写入后 1 小时过期
            .recordStats()
            .build();

    /**
     * 进程内单飞（SingleFlight）表：同一实例内并发查询同一未命中热点 noteId 时，合并为一次回源
     */
    private final ConcurrentHashMap<Long, CompletableFuture<FindNoteDetailRspVO>> inFlightLoads = new ConcurrentHashMap<>();

    @Resource
    private RedisTemplate<String, String> redisTemplate;

    @Resource(name = "taskExecutor")
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @Value("${noteflow.note.cache-mode:level2}")
    private String cacheMode = CACHE_MODE_LEVEL2;

    private MeterRegistry meterRegistry;

    @Autowired(required = false)
    public void bindMeterRegistry(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        if (Objects.nonNull(meterRegistry)) {
            CaffeineCacheMetrics.monitor(meterRegistry, localCache, "noteflow_note_detail_local");
        }
    }

    private void recordCacheLayer(String layer) {
        if (Objects.nonNull(meterRegistry)) {
            meterRegistry.counter("noteflow_note_detail_cache_requests_total", "layer", layer).increment();
        }
    }

    /**
     * 按配置的两级缓存策略查询笔记详情；未命中时通过 SingleFlight + Redis 互斥锁防击穿回源
     *
     * @param noteId 笔记 ID
     * @param loader 缓存未命中时的回源加载器（返回 null 表示笔记不存在）
     * @return 笔记详情 VO
     */
    public FindNoteDetailRspVO getOrLoad(Long noteId, Supplier<FindNoteDetailRspVO> loader) {
        // 压测开关：决定本次请求走哪层缓存
        boolean useLocalCache = CACHE_MODE_LEVEL2.equalsIgnoreCase(cacheMode);
        boolean useRedisCache = useLocalCache || CACHE_MODE_REDIS.equalsIgnoreCase(cacheMode);

        // A 组基准模式：不读不写任何缓存，每次请求都走数据库
        if (!useRedisCache) {
            FindNoteDetailRspVO loaded = loader.get();
            if (Objects.isNull(loaded)) {
                throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
            }
            return loaded;
        }

        // 先从本地缓存中查询（仅 C 组）
        if (useLocalCache) {
            String findNoteDetailRspVOStrLocalCache = localCache.getIfPresent(noteId);
            if (StringUtils.isNotBlank(findNoteDetailRspVOStrLocalCache)) {
                log.info("==> 命中了本地缓存；{}", findNoteDetailRspVOStrLocalCache);
                recordCacheLayer("l1");
                return parseCachedValueOrThrowNotFound(findNoteDetailRspVOStrLocalCache);
            }
        }

        // 从 Redis 缓存中获取（B、C 组）
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        FindNoteDetailRspVO redisHit = getFromRedisAndBackfillLocal(noteId, noteDetailRedisKey, useLocalCache);
        if (Objects.nonNull(redisHit)) {
            recordCacheLayer("l2");
            return redisHit;
        }

        // 缓存均未命中，进入 SingleFlight（合并同实例对同一热点 noteId 的并发回源）
        return loadWithSingleFlight(noteId, noteDetailRedisKey, useLocalCache, loader);
    }

    /**
     * 仅从两级缓存读取笔记详情（不触发回源）；若命中防穿透空值，直接抛出 NOTE_NOT_FOUND
     *
     * @param noteId 笔记 ID
     * @return 缓存命中返回 VO，未命中返回 null
     */
    public FindNoteDetailRspVO getFromCacheOnly(Long noteId) {
        // 先从本地缓存校验
        String findNoteDetailRspVOStrLocalCache = localCache.getIfPresent(noteId);
        if (StringUtils.isNotBlank(findNoteDetailRspVOStrLocalCache)) {
            return parseCachedValueOrThrowNotFound(findNoteDetailRspVOStrLocalCache);
        }

        // 再从 Redis 中校验
        String noteDetailRedisKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String noteDetailJson = redisTemplate.opsForValue().get(noteDetailRedisKey);
        if (StringUtils.isNotBlank(noteDetailJson)) {
            return parseCachedValueOrThrowNotFound(noteDetailJson);
        }
        return null;
    }

    /**
     * 删除本地笔记缓存
     *
     * @param noteId 笔记 ID
     */
    public void invalidateLocalCache(Long noteId) {
        localCache.invalidate(noteId);
    }

    /**
     * 进程内 SingleFlight：确保同实例下同一 noteId 只有一个线程执行回源，其余线程复用其结果
     */
    private FindNoteDetailRspVO loadWithSingleFlight(Long noteId,
                                                     String noteDetailRedisKey,
                                                     boolean useLocalCache,
                                                     Supplier<FindNoteDetailRspVO> loader) {
        CompletableFuture<FindNoteDetailRspVO> newFuture = new CompletableFuture<>();
        CompletableFuture<FindNoteDetailRspVO> existingFuture = inFlightLoads.putIfAbsent(noteId, newFuture);

        if (Objects.nonNull(existingFuture)) {
            // 已有同 noteId 的回源请求在执行中，复用其结果，避免本机并发击穿
            try {
                return existingFuture.join();
            } catch (CompletionException e) {
                if (e.getCause() instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw e;
            }
        }

        try {
            FindNoteDetailRspVO result = loadWithDistributedMutex(noteId, noteDetailRedisKey, useLocalCache, loader);
            newFuture.complete(result);
            return result;
        } catch (Throwable t) {
            newFuture.completeExceptionally(t);
            if (t instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (t instanceof Error error) {
                throw error;
            }
            throw new RuntimeException(t);
        } finally {
            inFlightLoads.remove(noteId, newFuture);
        }
    }

    /**
     * 跨实例 Redis 互斥锁防击穿：抢到锁后二次检查 Redis，再回源并写回缓存
     */
    private FindNoteDetailRspVO loadWithDistributedMutex(Long noteId,
                                                         String noteDetailRedisKey,
                                                         boolean useLocalCache,
                                                         Supplier<FindNoteDetailRspVO> loader) {
        String lockKey = RedisKeyConstants.buildNoteDetailLockKey(noteId);
        String lockToken = UUID.randomUUID().toString();

        for (int attempt = 0; attempt <= LOCK_RETRY_TIMES; attempt++) {
            Boolean locked = tryLock(lockKey, lockToken);
            if (Boolean.TRUE.equals(locked)) {
                try {
                    // Double-Check：拿到锁后再查一次 Redis，避免前一个持锁实例刚完成回源
                    FindNoteDetailRspVO doubleCheckHit = getFromRedisAndBackfillLocal(noteId, noteDetailRedisKey, useLocalCache);
                    if (Objects.nonNull(doubleCheckHit)) {
                        return doubleCheckHit;
                    }

                    // 真正回源查询数据库与下游 RPC
                    return loadFromSourceAndPopulateCache(noteId, noteDetailRedisKey, useLocalCache, loader);
                } finally {
                    unlockQuietly(lockKey, lockToken);
                }
            }

            // 未抢到锁：短休眠后重查 Redis，等待持锁实例回填缓存
            if (attempt < LOCK_RETRY_TIMES) {
                sleepQuietly(LOCK_RETRY_SLEEP_MS);
                FindNoteDetailRspVO retryHit = getFromRedisAndBackfillLocal(noteId, noteDetailRedisKey, useLocalCache);
                if (Objects.nonNull(retryHit)) {
                    return retryHit;
                }
            }
        }

        // 兜底：若多次重试仍未命中（如持锁实例超时或异常），直接回源一次避免请求失败
        return loadFromSourceAndPopulateCache(noteId, noteDetailRedisKey, useLocalCache, loader);
    }

    /**
     * 执行回源加载并写入缓存（空值短 TTL 防穿透，正常数据随机 TTL 防雪崩）
     */
    private FindNoteDetailRspVO loadFromSourceAndPopulateCache(Long noteId,
                                                               String noteDetailRedisKey,
                                                               boolean useLocalCache,
                                                               Supplier<FindNoteDetailRspVO> loader) {
        recordCacheLayer("db");
        FindNoteDetailRspVO findNoteDetailRspVO = loader.get();

        // 若该笔记不存在，写入短 TTL 空值到 Redis 防穿透，并抛出业务异常
        // 注：空值不写入 1 小时过期时间的本地缓存，避免短时间新建/恢复后本地长期误判不存在
        if (Objects.isNull(findNoteDetailRspVO)) {
            // 防止缓存穿透，将空数据存入 Redis 缓存 (过期时间不宜设置过长)
            // 保底1分钟 + 随机秒数
            long expireSeconds = 60 + RandomUtil.randomInt(60);
            redisTemplate.opsForValue().set(noteDetailRedisKey, NULL_CACHE_VALUE, expireSeconds, TimeUnit.SECONDS);
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }

        String noteDetailJson = JsonUtils.toJsonString(findNoteDetailRspVO);
        // 过期时间（保底1天 + 随机秒数，将缓存过期时间打散，防止同一时间大量缓存失效，导致数据库压力太大）
        long expireSeconds = 60 * 60 * 24 + RandomUtil.randomInt(60 * 60 * 24);
        // 同步写入 Redis，保证持锁释放后其他等待实例能立刻读到最新缓存
        redisTemplate.opsForValue().set(noteDetailRedisKey, noteDetailJson, expireSeconds, TimeUnit.SECONDS);

        if (useLocalCache) {
            localCache.put(noteId, noteDetailJson);
        }

        return findNoteDetailRspVO;
    }

    /**
     * 从 Redis 读取缓存，若命中空值抛 NOTE_NOT_FOUND，若命中正常值则异步回填本地缓存（仅 C 组）
     */
    private FindNoteDetailRspVO getFromRedisAndBackfillLocal(Long noteId,
                                                             String noteDetailRedisKey,
                                                             boolean useLocalCache) {
        String noteDetailJson = redisTemplate.opsForValue().get(noteDetailRedisKey);
        if (StringUtils.isBlank(noteDetailJson)) {
            return null;
        }

        FindNoteDetailRspVO findNoteDetailRspVO = parseCachedValueOrThrowNotFound(noteDetailJson);
        // 异步线程中将笔记详情回填本地缓存（仅 C 组）
        if (useLocalCache) {
            backfillLocalCacheAsync(noteId, noteDetailJson);
        }
        return findNoteDetailRspVO;
    }

    /**
     * 解析缓存 JSON；若命中防穿透空值占位符（或反序列化为空），统一抛出 NOTE_NOT_FOUND，保持与查库语义一致
     */
    private FindNoteDetailRspVO parseCachedValueOrThrowNotFound(String cachedJson) {
        if (NULL_CACHE_VALUE.equalsIgnoreCase(cachedJson.trim())) {
            recordCacheLayer("null_hit");
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }
        FindNoteDetailRspVO vo = JsonUtils.parseObject(cachedJson, FindNoteDetailRspVO.class);
        if (Objects.isNull(vo)) {
            throw new BizException(ResponseCodeEnum.NOTE_NOT_FOUND);
        }
        return vo;
    }

    private void backfillLocalCacheAsync(Long noteId, String noteDetailJson) {
        if (Objects.nonNull(threadPoolTaskExecutor)) {
            threadPoolTaskExecutor.submit(() -> localCache.put(noteId, noteDetailJson));
        } else {
            localCache.put(noteId, noteDetailJson);
        }
    }

    private Boolean tryLock(String lockKey, String lockToken) {
        try {
            return redisTemplate.opsForValue().setIfAbsent(lockKey, lockToken, LOCK_EXPIRE_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            // Redis 加锁异常时降级放行，避免影响主链路
            log.warn("==> 获取笔记详情互斥锁异常，降级回源, lockKey: {}", lockKey, e);
            return Boolean.TRUE;
        }
    }

    private void unlockQuietly(String lockKey, String lockToken) {
        try {
            redisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(lockKey), lockToken);
        } catch (Exception e) {
            log.warn("==> 释放笔记详情互斥锁异常, lockKey: {}", lockKey, e);
        }
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
