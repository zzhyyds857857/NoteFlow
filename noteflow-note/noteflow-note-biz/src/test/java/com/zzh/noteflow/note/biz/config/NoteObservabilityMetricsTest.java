package com.zzh.noteflow.note.biz.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.cache.NoteDetailCacheManager;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证笔记服务核心 Micrometer / Prometheus 业务指标：
 * 1. 两级缓存 L1/L2/DB/NullHit 分层计数与 Caffeine 原生缓存指标；
 * 2. noteDetailExecutor 与 taskExecutor 线程池队列与活跃线程 Gauge。
 */
@ExtendWith(MockitoExtension.class)
class NoteObservabilityMetricsTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @Test
    void noteDetailCacheManager_shouldExposeLayeredCacheCountersAndCaffeineMetrics() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        NoteDetailCacheManager cacheManager = new NoteDetailCacheManager();
        ReflectionTestUtils.setField(cacheManager, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(cacheManager, "cacheMode", NoteDetailCacheManager.CACHE_MODE_LEVEL2);
        cacheManager.bindMeterRegistry(registry);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        // 1. 冷回源 DB（写 Redis + 写 L1）
        Long noteId = 1001L;
        String key = RedisKeyConstants.buildNoteDetailKey(noteId);
        String lockKey = RedisKeyConstants.buildNoteDetailLockKey(noteId);
        when(valueOperations.get(key)).thenReturn(null);
        when(valueOperations.setIfAbsent(eq(lockKey), anyString(), anyLong(), eq(TimeUnit.SECONDS))).thenReturn(true);

        FindNoteDetailRspVO loaded = cacheManager.getOrLoad(noteId,
                () -> FindNoteDetailRspVO.builder().id(noteId).title("热帖").build());
        assertEquals("热帖", loaded.getTitle());

        // 2. 再次查询命中 L1
        cacheManager.getOrLoad(noteId, () -> fail("应命中 L1 本地缓存"));

        // 3. 命中 Redis L2（新 noteId）
        Long noteId2 = 1002L;
        String key2 = RedisKeyConstants.buildNoteDetailKey(noteId2);
        when(valueOperations.get(key2)).thenReturn(JsonUtils.toJsonString(
                FindNoteDetailRspVO.builder().id(noteId2).title("L2命中").build()));
        cacheManager.getOrLoad(noteId2, () -> fail("应命中 L2 Redis 缓存"));

        // 4. 命中防穿透空值占位
        Long missingId = 404L;
        when(valueOperations.get(RedisKeyConstants.buildNoteDetailKey(missingId)))
                .thenReturn(NoteDetailCacheManager.NULL_CACHE_VALUE);
        assertThrows(BizException.class, () -> cacheManager.getOrLoad(missingId, () -> null));

        assertEquals(1.0, registry.counter("noteflow_note_detail_cache_requests_total", "layer", "db").count());
        assertEquals(1.0, registry.counter("noteflow_note_detail_cache_requests_total", "layer", "l1").count());
        assertEquals(1.0, registry.counter("noteflow_note_detail_cache_requests_total", "layer", "l2").count());
        assertEquals(1.0, registry.counter("noteflow_note_detail_cache_requests_total", "layer", "null_hit").count());
        assertNotNull(registry.find("cache.gets").tag("cache", "noteflow_note_detail_local").functionCounter());
    }

    @Test
    @SuppressWarnings("unchecked")
    void threadPoolConfig_shouldRegisterGaugesForNoteDetailAndTaskExecutors() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ObjectProvider<io.micrometer.core.instrument.MeterRegistry> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(registry);

        ThreadPoolConfig config = new ThreadPoolConfig();
        ThreadPoolTaskExecutor taskExecutor = config.taskExecutor(provider);
        ThreadPoolTaskExecutor detailExecutor = config.noteDetailExecutor(provider);
        try {
            assertNotNull(registry.find("noteflow_threadpool_active").tag("pool", "noteDetailExecutor").gauge());
            assertNotNull(registry.find("noteflow_threadpool_queue_size").tag("pool", "noteDetailExecutor").gauge());
            assertEquals(200.0, registry.find("noteflow_threadpool_queue_remaining").tag("pool", "noteDetailExecutor").gauge().value());
            assertNotNull(registry.find("noteflow_threadpool_active").tag("pool", "taskExecutor").gauge());
        } finally {
            taskExecutor.shutdown();
            detailExecutor.shutdown();
        }
    }
}
