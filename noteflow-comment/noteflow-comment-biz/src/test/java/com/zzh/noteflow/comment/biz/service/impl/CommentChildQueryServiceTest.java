package com.zzh.noteflow.comment.biz.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.CommentDO;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentDOMapper;
import com.zzh.noteflow.comment.biz.enums.CommentLevelEnum;
import com.zzh.noteflow.comment.biz.model.dto.FindChildCommentPageListReqDTO;
import com.zzh.noteflow.comment.biz.model.vo.FindChildCommentItemRspVO;
import com.zzh.noteflow.comment.biz.rpc.KeyValueRpcService;
import com.zzh.noteflow.comment.biz.rpc.UserRpcService;
import com.zzh.noteflow.kv.dto.rsp.FindCommentContentRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CommentChildQueryService 零依赖单元测试：
 * 1. ZSet 命中部分子评论详情、部分过期回源 DB 时：合并并按 commentId 升序返回；
 * 2. 验证回源多条子评论时，异步写 Redis 仅提交 1 次批量任务（修复原循环内重复提交的并发隐患）；
 * 3. 验证回复非一级评论时正确填充 replyUserName / replyUserId。
 */
@ExtendWith(MockitoExtension.class)
class CommentChildQueryServiceTest {

    @Mock
    private CommentDOMapper commentDOMapper;

    @Mock
    private KeyValueRpcService keyValueRpcService;

    @Mock
    private UserRpcService userRpcService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private ZSetOperations<String, Object> zSetOperations;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    private CommentCacheSyncService commentCacheSyncService;
    private CommentChildQueryService childQueryService;

    @BeforeAll
    static void initJson() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @BeforeEach
    void setUp() {
        commentCacheSyncService = spy(new CommentCacheSyncService());
        ReflectionTestUtils.setField(commentCacheSyncService, "commentDOMapper", commentDOMapper);
        ReflectionTestUtils.setField(commentCacheSyncService, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(commentCacheSyncService, "threadPoolTaskExecutor", threadPoolTaskExecutor);

        childQueryService = new CommentChildQueryService();
        ReflectionTestUtils.setField(childQueryService, "commentDOMapper", commentDOMapper);
        ReflectionTestUtils.setField(childQueryService, "keyValueRpcService", keyValueRpcService);
        ReflectionTestUtils.setField(childQueryService, "userRpcService", userRpcService);
        ReflectionTestUtils.setField(childQueryService, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(childQueryService, "threadPoolTaskExecutor", threadPoolTaskExecutor);
        ReflectionTestUtils.setField(childQueryService, "commentCacheSyncService", commentCacheSyncService);

        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        lenient().when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().doAnswer(inv -> {
            Runnable r = inv.getArgument(0);
            r.run();
            return null;
        }).when(threadPoolTaskExecutor).execute(any(Runnable.class));
        lenient().doNothing().when(commentCacheSyncService).batchAddCommentDetailJson2Redis(anyMap());
    }

    @Test
    void findChildCommentPageList_whenMixedCacheHitAndDbFallback_shouldAssembleAndSyncOnce() {
        Long parentId = 500L;
        String countKey = RedisKeyConstants.buildCountCommentKey(parentId);
        String zsetKey = RedisKeyConstants.buildChildCommentListKey(parentId);

        when(hashOperations.get(countKey, RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL)).thenReturn(4L);
        when(redisTemplate.hasKey(zsetKey)).thenReturn(true);
        // offset = (1-1)*6 + 1 = 1
        Set<Object> childIds = new LinkedHashSet<>(List.of(501L, 502L, 503L));
        when(zSetOperations.rangeByScore(zsetKey, 0, Double.MAX_VALUE, 1L, 6L)).thenReturn(childIds);

        // 501 命中 Redis 详情缓存，502/503 过期未命中需回源 DB
        FindChildCommentItemRspVO cached501 = FindChildCommentItemRspVO.builder()
                .commentId(501L).userId(1L).nickname("用户1").content("缓存子评").likeTotal(0L).build();
        when(valueOperations.multiGet(List.of(
                RedisKeyConstants.buildCommentDetailKey(501L),
                RedisKeyConstants.buildCommentDetailKey(502L),
                RedisKeyConstants.buildCommentDetailKey(503L)
        ))).thenReturn(Arrays.asList(JsonUtils.toJsonString(cached501), null, null));

        // 501 的最新计数从 Hash 管道返回 likeTotal=7
        when(redisTemplate.executePipelined(any(SessionCallback.class)))
                .thenReturn(List.of(Map.of(RedisKeyConstants.FIELD_LIKE_TOTAL, 7L)));

        // 502 与 503 回源 DB（其中 503 回复的是 502，而非一级评论 500）
        CommentDO c502 = new CommentDO();
        c502.setId(502L);
        c502.setNoteId(99L);
        c502.setParentId(parentId);
        c502.setReplyCommentId(parentId);
        c502.setUserId(2L);
        c502.setContentUuid("uuid-502");
        c502.setIsContentEmpty(false);
        c502.setLevel(CommentLevelEnum.TWO.getCode());
        c502.setLikeTotal(2L);
        c502.setCreateTime(LocalDateTime.now().minusMinutes(2));

        CommentDO c503 = new CommentDO();
        c503.setId(503L);
        c503.setNoteId(99L);
        c503.setParentId(parentId);
        c503.setReplyCommentId(502L);
        c503.setReplyUserId(2L);
        c503.setUserId(3L);
        c503.setContentUuid("uuid-503");
        c503.setIsContentEmpty(false);
        c503.setLevel(CommentLevelEnum.TWO.getCode());
        c503.setLikeTotal(1L);
        c503.setCreateTime(LocalDateTime.now().minusMinutes(1));

        when(commentDOMapper.selectByCommentIds(List.of(502L, 503L))).thenReturn(List.of(c502, c503));
        when(keyValueRpcService.batchFindCommentContent(eq(99L), anyList())).thenReturn(List.of(
                FindCommentContentRspVO.builder().contentId("uuid-502").content("回源子评502").build(),
                FindCommentContentRspVO.builder().contentId("uuid-503").content("回复502的子评").build()
        ));
        when(userRpcService.findByIds(anyList())).thenReturn(List.of(
                FindUserByIdRspVO.builder().id(2L).nickName("用户2").avatar("a2.png").build(),
                FindUserByIdRspVO.builder().id(3L).nickName("用户3").avatar("a3.png").build()
        ));

        PageResponse<FindChildCommentItemRspVO> rsp = childQueryService.findChildCommentPageList(
                FindChildCommentPageListReqDTO.builder().parentCommentId(parentId).pageNo(1).build());

        assertTrue(rsp.isSuccess());
        assertEquals(4L, rsp.getTotalCount());
        assertEquals(List.of(501L, 502L, 503L),
                rsp.getData().stream().map(FindChildCommentItemRspVO::getCommentId).toList());
        assertEquals(7L, rsp.getData().get(0).getLikeTotal());
        assertEquals("用户2", rsp.getData().get(2).getReplyUserName());
        assertEquals(2L, rsp.getData().get(2).getReplyUserId());

        // 关键回归校验：回源 2 条子评论，异步回填 Redis 仅提交 1 次而非 2 次
        verify(threadPoolTaskExecutor, times(1)).execute(any(Runnable.class));
        verify(commentCacheSyncService, times(1)).batchAddCommentDetailJson2Redis(argThat(map -> map.size() == 3));
    }
}
