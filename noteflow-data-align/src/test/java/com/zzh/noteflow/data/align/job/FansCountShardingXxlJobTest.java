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
class FansCountShardingXxlJobTest {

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
    private FansCountShardingXxlJob job;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
    }

    @Test
    void alignByShard_shouldRecountFansUpdateDbAndRedisRebuildUserSearchAndDeleteTemp() {
        String date = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String suffix = TableConstants.buildTableNameSuffix(date, 1);

        when(selectMapper.selectBatchFromDataAlignFansCountTempTable(suffix, 1000))
                .thenReturn(List.of(201L, 202L))
                .thenReturn(Collections.emptyList());

        when(selectMapper.selectCountFromFansTableByUserId(201L)).thenReturn(88);
        when(selectMapper.selectCountFromFansTableByUserId(202L)).thenReturn(0);
        when(updateMapper.updateUserFansTotalByUserId(201L, 88)).thenReturn(1);
        when(updateMapper.updateUserFansTotalByUserId(202L, 0)).thenReturn(0);

        String key201 = RedisKeyConstants.buildCountUserKey(201L);
        when(redisTemplate.hasKey(key201)).thenReturn(true);

        int processed = job.alignByShard(1, 3);

        assertEquals(2, processed);
        verify(hashOperations).put(key201, RedisKeyConstants.FIELD_FANS_TOTAL, 88);
        verify(redisTemplate, never()).hasKey(RedisKeyConstants.buildCountUserKey(202L));
        verify(searchRpcService).rebuildUserDocument(201L);
        verify(searchRpcService).rebuildUserDocument(202L);
        verify(deleteMapper).batchDeleteDataAlignFansCountTempTable(suffix, List.of(201L, 202L));
    }
}
