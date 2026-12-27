package com.zzh.noteflow.data.align.job;

import com.zzh.noteflow.data.align.constant.RedisKeyConstants;
import com.zzh.noteflow.data.align.constant.TableConstants;
import com.zzh.noteflow.data.align.domain.mapper.DeleteMapper;
import com.zzh.noteflow.data.align.domain.mapper.SelectMapper;
import com.zzh.noteflow.data.align.domain.mapper.UpdateMapper;
import com.zzh.noteflow.data.align.rpc.SearchRpcService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NoteLikeCountShardingXxlJobTest {

    @Mock
    private SelectMapper selectMapper;

    @Mock
    private UpdateMapper updateMapper;

    @Mock
    private DeleteMapper deleteMapper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private SearchRpcService searchRpcService;

    @InjectMocks
    private NoteLikeCountShardingXxlJob job;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
    }

    @Test
    void alignByShard_shouldProcessBatchesUpdateDbAndExistingRedisRebuildSearchAndDeleteTemp() {
        String date = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String suffix = TableConstants.buildTableNameSuffix(date, 2);

        when(selectMapper.selectBatchFromDataAlignNoteLikeCountTempTable(suffix, 1000))
                .thenReturn(List.of(1001L, 1002L))
                .thenReturn(Collections.emptyList());

        when(selectMapper.selectCountFromNoteLikeTableByUserId(1001L)).thenReturn(15);
        when(selectMapper.selectCountFromNoteLikeTableByUserId(1002L)).thenReturn(0);
        when(updateMapper.updateNoteLikeTotalByUserId(1001L, 15)).thenReturn(1);
        when(updateMapper.updateNoteLikeTotalByUserId(1002L, 0)).thenReturn(1);

        String key1001 = RedisKeyConstants.buildCountNoteKey(1001L);
        String key1002 = RedisKeyConstants.buildCountNoteKey(1002L);
        when(redisTemplate.hasKey(key1001)).thenReturn(true);
        when(redisTemplate.hasKey(key1002)).thenReturn(false);

        int processed = job.alignByShard(2, 4);

        assertEquals(2, processed);
        verify(hashOperations).put(key1001, RedisKeyConstants.FIELD_LIKE_TOTAL, 15);
        verify(hashOperations, never()).put(eq(key1002), any(), any());
        verify(searchRpcService).rebuildNoteDocument(1001L);
        verify(searchRpcService).rebuildNoteDocument(1002L);
        verify(deleteMapper).batchDeleteDataAlignNoteLikeCountTempTable(suffix, List.of(1001L, 1002L));
    }
}
