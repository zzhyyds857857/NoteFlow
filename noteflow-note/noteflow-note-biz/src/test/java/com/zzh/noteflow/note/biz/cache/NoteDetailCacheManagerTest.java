package com.zzh.noteflow.note.biz.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.vo.FindNoteDetailRspVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * NoteDetailCacheManager 单元测试：
 * 1. 空值缓存防穿透语义一致性（命中 "null" 抛 NOTE_NOT_FOUND）；
 * 2. 回源为空写入 Redis 短 TTL 空值，不污染本地 1 小时缓存；
 * 3. 进程内 SingleFlight 合并并发回源；
 * 4. 跨实例 Redis 互斥锁 Double-Check 与安全释放；
 * 5. cache-mode=none 基准直查模式不访问缓存。
 */
@ExtendWith(MockitoExtension.class)
class NoteDetailCacheManagerTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private NoteDetailCacheManager cacheManager;

    @BeforeAll
    static void initJsonUtils() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @BeforeEach
    void setUp() {
        cacheManager = new NoteDetailCacheManager();
        ReflectionTestUtils.setField(cacheManager, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(cacheManager, "cacheMode", NoteDetailCacheManager.CACHE_MODE_LEVEL2);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void getOrLoad_whenRedisHitsNullPlaceholder_shouldThrowNoteNotFoundInsteadOfReturningNull() {
        Long noteId = 1001L;
        when(valueOperations.get(RedisKeyConstants.buildNoteDetailKey(noteId)))
                .thenReturn(NoteDetailCacheManager.NULL_CACHE_VALUE);

        AtomicInteger loaderCalls = new AtomicInteger(0);
        BizException ex = assertThrows(BizException.class,
                () -> cacheManager.getOrLoad(noteId, () -> {
                    loaderCalls.incrementAndGet();
                    return null;
                }));

        assertEquals(ResponseCodeEnum.NOTE_NOT_FOUND.getErrorCode(), ex.getErrorCode());
        assertEquals(0, loaderCalls.get());
    }

    @Test
    void getOrLoad_whenSourceReturnsNull_shouldCacheNullInRedisWithShortTtlAndThrowNotFound() {
        Long noteId = 1002L;
        String detailKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String lockKey = RedisKeyConstants.buildNoteDetailLockKey(noteId);

        when(valueOperations.get(detailKey)).thenReturn(null);
        when(valueOperations.setIfAbsent(eq(lockKey), anyString(), eq(10L), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.TRUE);

        BizException ex = assertThrows(BizException.class,
                () -> cacheManager.getOrLoad(noteId, () -> null));

        assertEquals(ResponseCodeEnum.NOTE_NOT_FOUND.getErrorCode(), ex.getErrorCode());
        verify(valueOperations).set(eq(detailKey), eq(NoteDetailCacheManager.NULL_CACHE_VALUE),
                longThat(ttl -> ttl >= 60 && ttl < 120), eq(TimeUnit.SECONDS));
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(lockKey)), anyString());
    }

    @Test
    void getOrLoad_underConcurrentColdMiss_shouldCollapseIntoSingleSourceLoadViaSingleFlight() throws Exception {
        Long noteId = 1003L;
        String detailKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String lockKey = RedisKeyConstants.buildNoteDetailLockKey(noteId);

        when(valueOperations.get(detailKey)).thenReturn(null);
        when(valueOperations.setIfAbsent(eq(lockKey), anyString(), eq(10L), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.TRUE);

        AtomicInteger loaderCalls = new AtomicInteger(0);
        FindNoteDetailRspVO expected = FindNoteDetailRspVO.builder()
                .id(noteId)
                .title("热点笔记")
                .creatorId(104L)
                .visible(0)
                .build();

        int concurrency = 10;
        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<FindNoteDetailRspVO>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < concurrency; i++) {
                futures.add(pool.submit(() -> {
                    startGate.await();
                    return cacheManager.getOrLoad(noteId, () -> {
                        loaderCalls.incrementAndGet();
                        try {
                            Thread.sleep(80);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        return expected;
                    });
                }));
            }
            startGate.countDown();

            for (Future<FindNoteDetailRspVO> f : futures) {
                FindNoteDetailRspVO vo = f.get(5, TimeUnit.SECONDS);
                assertNotNull(vo);
                assertEquals(noteId, vo.getId());
                assertEquals("热点笔记", vo.getTitle());
            }
        } finally {
            pool.shutdownNow();
        }

        // 10 个并发线程请求同一未命中热点 noteId，实际回源仅执行 1 次
        assertEquals(1, loaderCalls.get());
        verify(redisTemplate, times(1)).execute(any(RedisScript.class), eq(List.of(lockKey)), anyString());
    }

    @Test
    void getOrLoad_whenLockNotAcquired_shouldWaitAndReadPopulatedRedisCache() {
        Long noteId = 1004L;
        String detailKey = RedisKeyConstants.buildNoteDetailKey(noteId);
        String lockKey = RedisKeyConstants.buildNoteDetailLockKey(noteId);

        FindNoteDetailRspVO cached = FindNoteDetailRspVO.builder()
                .id(noteId)
                .title("其他实例已回填")
                .creatorId(105L)
                .visible(0)
                .build();
        String cachedJson = JsonUtils.toJsonString(cached);

        // 首次读未命中，未抢到锁退避一次后再读命中 Redis
        when(valueOperations.get(detailKey)).thenReturn(null, cachedJson);
        when(valueOperations.setIfAbsent(eq(lockKey), anyString(), eq(10L), eq(TimeUnit.SECONDS)))
                .thenReturn(Boolean.FALSE);

        AtomicInteger loaderCalls = new AtomicInteger(0);
        FindNoteDetailRspVO result = cacheManager.getOrLoad(noteId, () -> {
            loaderCalls.incrementAndGet();
            return null;
        });

        assertEquals("其他实例已回填", result.getTitle());
        assertEquals(0, loaderCalls.get());
    }

    @Test
    void getOrLoad_whenCacheModeNone_shouldBypassRedisAndCallLoaderDirectly() {
        ReflectionTestUtils.setField(cacheManager, "cacheMode", NoteDetailCacheManager.CACHE_MODE_NONE);
        Long noteId = 1005L;
        FindNoteDetailRspVO expected = FindNoteDetailRspVO.builder().id(noteId).title("直查库").build();

        FindNoteDetailRspVO result = cacheManager.getOrLoad(noteId, () -> expected);

        assertEquals("直查库", result.getTitle());
        verify(valueOperations, never()).get(anyString());
        verify(valueOperations, never()).set(anyString(), anyString(), anyLong(), any());
    }
}
