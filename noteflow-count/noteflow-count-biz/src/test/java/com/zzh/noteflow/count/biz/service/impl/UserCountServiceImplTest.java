package com.zzh.noteflow.count.biz.service.impl;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.count.biz.domain.dataobject.UserCountDO;
import com.zzh.noteflow.count.biz.domain.mapper.UserCountDOMapper;
import com.zzh.noteflow.count.dto.FindUserCountsByIdsReqDTO;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * UserCountServiceImpl#findUsersCountData 单元测试：
 * 1. Redis Pipeline 全部命中时直接返回，不查询 DB；
 * 2. 部分缺失时批量查 DB 补齐，无 DB 记录的用户兜底返回 0，并异步回填 Redis。
 */
@ExtendWith(MockitoExtension.class)
class UserCountServiceImplTest {

    @Mock
    private UserCountDOMapper userCountDOMapper;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @InjectMocks
    private UserCountServiceImpl userCountService;

    @BeforeEach
    void setUp() {
        lenient().when(threadPoolTaskExecutor.submit(any(Runnable.class))).thenAnswer(inv -> {
            Runnable task = inv.getArgument(0);
            task.run();
            return null;
        });
    }

    @Test
    void findUsersCountData_whenAllHitRedis_shouldReturnDirectlyWithoutDbQuery() {
        // 顺序：[collectTotal, fansTotal, noteTotal, followingTotal, likeTotal]
        when(redisTemplate.executePipelined(any(SessionCallback.class))).thenReturn(List.of(
                List.of(10, 20, 5, 3, 100),
                List.of(1L, 2L, 3L, 4L, 5L)
        ));

        Response<List<FindUserCountsByIdRspVO>> rsp = userCountService.findUsersCountData(
                FindUserCountsByIdsReqDTO.builder().userIds(List.of(104L, 105L)).build());

        assertTrue(rsp.isSuccess());
        assertEquals(2, rsp.getData().size());
        assertEquals(104L, rsp.getData().get(0).getUserId());
        assertEquals(20L, rsp.getData().get(0).getFansTotal());
        assertEquals(5L, rsp.getData().get(0).getNoteTotal());
        assertEquals(105L, rsp.getData().get(1).getUserId());
        assertEquals(2L, rsp.getData().get(1).getFansTotal());
        assertEquals(3L, rsp.getData().get(1).getNoteTotal());
        verify(userCountDOMapper, never()).selectByUserIds(anyList());
    }

    @Test
    void findUsersCountData_whenPartialMiss_shouldFallbackToDbAndDefaultMissingUserToZero() {
        // 104 全部命中；105 缓存缺失（DB 有记录）；106 缓存缺失（DB 无记录）
        when(redisTemplate.executePipelined(any(SessionCallback.class)))
                .thenReturn(List.of(
                        List.of(1, 2, 3, 4, 5),
                        Arrays.asList(null, null, null, null, null),
                        Arrays.asList(null, null, null, null, null)
                ))
                .thenReturn(List.of()); // 异步回填 pipeline

        when(userCountDOMapper.selectByUserIds(List.of(105L, 106L))).thenReturn(List.of(
                UserCountDO.builder()
                        .userId(105L)
                        .collectTotal(6L)
                        .fansTotal(18L)
                        .noteTotal(7L)
                        .followingTotal(9L)
                        .likeTotal(30L)
                        .build()
        ));

        Response<List<FindUserCountsByIdRspVO>> rsp = userCountService.findUsersCountData(
                FindUserCountsByIdsReqDTO.builder().userIds(List.of(104L, 105L, 106L)).build());

        assertTrue(rsp.isSuccess());
        assertEquals(3, rsp.getData().size());
        verify(userCountDOMapper).selectByUserIds(List.of(105L, 106L));

        FindUserCountsByIdRspVO vo105 = rsp.getData().get(1);
        assertEquals(105L, vo105.getUserId());
        assertEquals(18L, vo105.getFansTotal());
        assertEquals(7L, vo105.getNoteTotal());

        FindUserCountsByIdRspVO vo106 = rsp.getData().get(2);
        assertEquals(106L, vo106.getUserId());
        assertEquals(0L, vo106.getFansTotal());
        assertEquals(0L, vo106.getNoteTotal());
        assertEquals(0L, vo106.getLikeTotal());
        verify(threadPoolTaskExecutor, times(1)).submit(any(Runnable.class));
    }
}
