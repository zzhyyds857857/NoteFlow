package com.zzh.noteflow.user.relation.biz.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.vo.FindUserCountsByIdRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import com.zzh.noteflow.user.relation.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.user.relation.biz.domain.dataobject.FollowingDO;
import com.zzh.noteflow.user.relation.biz.domain.mapper.FollowingDOMapper;
import com.zzh.noteflow.user.relation.biz.enums.LuaResultEnum;
import com.zzh.noteflow.user.relation.biz.model.dto.FindFansListReqDTO;
import com.zzh.noteflow.user.relation.biz.model.dto.FindFollowingListReqDTO;
import com.zzh.noteflow.user.relation.biz.model.dto.FollowUserReqDTO;
import com.zzh.noteflow.user.relation.biz.model.dto.UnfollowUserReqDTO;
import com.zzh.noteflow.user.relation.biz.model.vo.FindFansUserRspVO;
import com.zzh.noteflow.user.relation.biz.model.vo.FindFollowingUserRspVO;
import com.zzh.noteflow.user.relation.biz.rpc.CountRpcService;
import com.zzh.noteflow.user.relation.biz.rpc.UserRpcService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.messaging.Message;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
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

    @Mock
    private CountRpcService countRpcService;

    @Mock
    private FollowingDOMapper followingDOMapper;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @InjectMocks
    private RelationServiceImpl relationService;

    @BeforeAll
    static void initStatics() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), FollowingDO.class);
    }

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
    }

    @AfterEach
    void tearDown() {
        LoginUserContextHolder.remove();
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

    @Test
    void findFansList_whenCacheHit_shouldHydrateNoteTotalAndFansTotalFromCountRpc() {
        Long targetUserId = 105L;
        String fansKey = RedisKeyConstants.buildUserFansKey(targetUserId);

        when(zSetOperations.zCard(fansKey)).thenReturn(2L);
        when(zSetOperations.reverseRangeByScore(fansKey, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, 0L, 10L))
                .thenReturn(new LinkedHashSet<>(List.of("104", "106")));
        when(userRpcService.findByIds(List.of(104L, 106L))).thenReturn(List.of(
                FindUserByIdRspVO.builder().id(104L).nickName("粉丝A").avatar("a.png").build(),
                FindUserByIdRspVO.builder().id(106L).nickName("粉丝B").avatar("b.png").build()
        ));
        when(countRpcService.findUsersCountByIds(List.of(104L, 106L))).thenReturn(List.of(
                FindUserCountsByIdRspVO.builder().userId(104L).noteTotal(12L).fansTotal(34L).build()
        ));

        PageResponse<FindFansUserRspVO> rsp = relationService.findFansList(
                FindFansListReqDTO.builder().userId(targetUserId).pageNo(1).build());

        assertTrue(rsp.isSuccess());
        assertEquals(2, rsp.getData().size());
        assertEquals(104L, rsp.getData().get(0).getUserId());
        assertEquals(12L, rsp.getData().get(0).getNoteTotal());
        assertEquals(34L, rsp.getData().get(0).getFansTotal());
        // 未返回计数的粉丝兜底为 0
        assertEquals(106L, rsp.getData().get(1).getUserId());
        assertEquals(0L, rsp.getData().get(1).getNoteTotal());
        assertEquals(0L, rsp.getData().get(1).getFansTotal());
    }

    @Test
    void findFansList_whenCountRpcFails_shouldDegradeCountsToZero() {
        Long targetUserId = 105L;
        String fansKey = RedisKeyConstants.buildUserFansKey(targetUserId);

        when(zSetOperations.zCard(fansKey)).thenReturn(1L);
        when(zSetOperations.reverseRangeByScore(fansKey, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, 0L, 10L))
                .thenReturn(new LinkedHashSet<>(List.of("104")));
        when(userRpcService.findByIds(List.of(104L))).thenReturn(List.of(
                FindUserByIdRspVO.builder().id(104L).nickName("粉丝A").avatar("a.png").build()
        ));
        when(countRpcService.findUsersCountByIds(List.of(104L)))
                .thenThrow(new RuntimeException("count service timeout"));

        PageResponse<FindFansUserRspVO> rsp = relationService.findFansList(
                FindFansListReqDTO.builder().userId(targetUserId).pageNo(1).build());

        assertTrue(rsp.isSuccess());
        assertEquals(1, rsp.getData().size());
        assertEquals(104L, rsp.getData().get(0).getUserId());
        assertEquals(0L, rsp.getData().get(0).getNoteTotal());
        assertEquals(0L, rsp.getData().get(0).getFansTotal());
    }

    @Test
    void follow_whenZSetNotExist_shouldQueryFollowingByUserIdNotPrimaryKey() {
        LoginUserContextHolder.setUserId(104L);
        when(userRpcService.findById(205L)).thenReturn(FindUserByIdRspVO.builder().id(205L).nickName("博主").build());
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any(), any()))
                .thenReturn(LuaResultEnum.ZSET_NOT_EXIST.getCode());
        when(followingDOMapper.selectList(any())).thenReturn(List.of());

        Response<Void> rsp = relationService.follow(FollowUserReqDTO.builder().followUserId(205L).build());

        assertTrue(rsp.isSuccess());
        verify(followingDOMapper).selectList(any());
        verify(followingDOMapper, never()).selectBatchIds(anyCollection());
        verify(rocketMQTemplate).asyncSendOrderly(anyString(), any(Message.class), eq("104"), any(SendCallback.class));
    }

    @Test
    void unfollow_whenZSetNotExist_shouldQueryFollowingByUserIdAndSendOrderlyMq() {
        LoginUserContextHolder.setUserId(104L);
        when(userRpcService.findById(205L)).thenReturn(FindUserByIdRspVO.builder().id(205L).nickName("博主").build());
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq(205L)))
                .thenReturn(LuaResultEnum.ZSET_NOT_EXIST.getCode())
                .thenReturn(LuaResultEnum.FOLLOW_SUCCESS.getCode());
        when(followingDOMapper.selectList(any())).thenReturn(List.of(
                FollowingDO.builder().userId(104L).followingUserId(205L).createTime(LocalDateTime.now()).build()
        ));

        Response<Void> rsp = relationService.unfollow(UnfollowUserReqDTO.builder().unfollowUserId(205L).build());

        assertTrue(rsp.isSuccess());
        verify(followingDOMapper).selectList(any());
        verify(followingDOMapper, never()).selectBatchIds(anyCollection());
        verify(rocketMQTemplate).asyncSendOrderly(anyString(), any(Message.class), eq("104"), any(SendCallback.class));
    }
}
