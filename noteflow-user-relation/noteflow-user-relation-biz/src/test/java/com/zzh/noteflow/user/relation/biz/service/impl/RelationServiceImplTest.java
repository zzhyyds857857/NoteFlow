package com.zzh.noteflow.user.relation.biz.service.impl;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import com.zzh.noteflow.user.relation.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.relation.biz.model.dto.FindFollowingListReqDTO;
import com.zzh.noteflow.user.relation.biz.model.vo.FindFollowingUserRspVO;
import com.zzh.noteflow.user.relation.biz.rpc.UserRpcService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * RelationServiceImpl#findFollowingList 单元测试：
 * 验证 Redis ZSet 缓存命中时返回的每一项 userId 为被关注用户自身 ID，而非查询者本人 ID。
 */
@ExtendWith(MockitoExtension.class)
class RelationServiceImplTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ZSetOperations<String, Object> zSetOperations;

    @Mock
    private UserRpcService userRpcService;

    @InjectMocks
    private RelationServiceImpl relationService;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
    }

    @Test
    void findFollowingList_whenCacheHit_shouldReturnEachFollowedUserIdInsteadOfQuerierId() {
        Long querierUserId = 104L;
        String redisKey = RedisKeyConstants.buildUserFollowingKey(querierUserId);

        Set<Object> cachedFollowedIds = new LinkedHashSet<>(List.of("201", "202"));
        when(zSetOperations.zCard(redisKey)).thenReturn(2L);
        when(zSetOperations.reverseRangeByScore(redisKey, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, 0L, 10L))
                .thenReturn(cachedFollowedIds);

        when(userRpcService.findByIds(List.of(201L, 202L))).thenReturn(List.of(
                FindUserByIdRspVO.builder()
                        .id(201L)
                        .nickName("博主A")
                        .avatar("https://cdn.example.com/a.png")
                        .introduction("intro A")
                        .build(),
                FindUserByIdRspVO.builder()
                        .id(202L)
                        .nickName("博主B")
                        .avatar("https://cdn.example.com/b.png")
                        .introduction("intro B")
                        .build()
        ));

        PageResponse<FindFollowingUserRspVO> rsp = relationService.findFollowingList(
                FindFollowingListReqDTO.builder().userId(querierUserId).pageNo(1).build());

        assertTrue(rsp.isSuccess());
        assertEquals(2L, rsp.getTotalCount());
        assertNotNull(rsp.getData());
        assertEquals(2, rsp.getData().size());
        assertEquals(201L, rsp.getData().get(0).getUserId());
        assertEquals("博主A", rsp.getData().get(0).getNickname());
        assertEquals(202L, rsp.getData().get(1).getUserId());
        assertEquals("博主B", rsp.getData().get(1).getNickname());
        assertNotEquals(querierUserId, rsp.getData().get(0).getUserId());
        assertNotEquals(querierUserId, rsp.getData().get(1).getUserId());
    }

    @Test
    void findFollowingList_whenPageNoExceedsTotalPage_shouldReturnNullDataWithoutRpc() {
        Long querierUserId = 104L;
        String redisKey = RedisKeyConstants.buildUserFollowingKey(querierUserId);

        when(zSetOperations.zCard(redisKey)).thenReturn(5L);

        PageResponse<FindFollowingUserRspVO> rsp = relationService.findFollowingList(
                FindFollowingListReqDTO.builder().userId(querierUserId).pageNo(2).build());

        assertTrue(rsp.isSuccess());
        assertNull(rsp.getData());
        assertEquals(5L, rsp.getTotalCount());
        verify(userRpcService, never()).findByIds(anyList());
    }
}
