package com.zzh.noteflow.comment.biz.cache;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CommentCacheManagerTest {

    @Test
    void shouldSupportSingleBatchPutGetInvalidateAndClear() {
        CommentCacheManager cacheManager = new CommentCacheManager();

        cacheManager.put(10L, "{\"commentId\":10}");
        assertEquals("{\"commentId\":10}", cacheManager.getIfPresent(10L));

        cacheManager.putAll(Map.of(20L, "{\"commentId\":20}", 30L, "{\"commentId\":30}"));
        Map<Long, String> batch = cacheManager.getAllPresent(List.of(10L, 20L, 99L));
        assertEquals(2, batch.size());
        assertEquals("{\"commentId\":20}", batch.get(20L));

        cacheManager.invalidate(10L);
        assertNull(cacheManager.getIfPresent(10L));

        cacheManager.clearAll();
        assertNull(cacheManager.getIfPresent(20L));
        assertNull(cacheManager.getIfPresent(30L));
    }

    @Test
    void shouldSafelyIgnoreNullArguments() {
        CommentCacheManager cacheManager = new CommentCacheManager();
        assertDoesNotThrow(() -> {
            assertNull(cacheManager.getIfPresent(null));
            cacheManager.put(null, null);
            cacheManager.putAll(null);
            cacheManager.invalidate(null);
        });
    }
}
