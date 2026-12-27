package com.zzh.noteflow.comment.biz.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.comment.biz.cache.CommentCacheManager;
import com.zzh.noteflow.comment.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.comment.biz.domain.dataobject.CommentDO;
import com.zzh.noteflow.comment.biz.domain.mapper.CommentDOMapper;
import com.zzh.noteflow.comment.biz.enums.CommentLevelEnum;
import com.zzh.noteflow.comment.biz.model.dto.FindCommentPageListReqDTO;
import com.zzh.noteflow.comment.biz.model.vo.FindCommentItemRspVO;
import com.zzh.noteflow.comment.biz.rpc.KeyValueRpcService;
import com.zzh.noteflow.comment.biz.rpc.UserRpcService;
import com.zzh.noteflow.kv.dto.rsp.FindCommentContentRspVO;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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
 * CommentServiceImpl#findCommentPageList 单元测试：
 * 1. 新发布一级评论写入 ZSet 后，旧评论命中本地缓存、新评论未命中时，精确回源新评论 ID（避免下标错位），
 *    且不向本地缓存写入空串污染，连续刷新均立即可见；
 * 2. ZSet 分页查询正确按 offset/pageSize 切片；
 * 3. DB 暂未查到记录时，不往本地缓存写入空串占位；
 * 4. 全部命中本地缓存时仍严格按 heat DESC, commentId DESC 排序。
 */
@ExtendWith(MockitoExtension.class)
class CommentServiceImplTest {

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

    private CommentCacheManager commentCacheManager;
    private CommentCacheSyncService commentCacheSyncService;
    private CommentOneLevelQueryService commentOneLevelQueryService;
    private CommentServiceImpl commentService;

    @BeforeAll
    static void initJsonUtils() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
    }

    @BeforeEach
    void setUp() {
        commentCacheManager = new CommentCacheManager();
        commentCacheSyncService = new CommentCacheSyncService();
        ReflectionTestUtils.setField(commentCacheSyncService, "commentDOMapper", commentDOMapper);
        ReflectionTestUtils.setField(commentCacheSyncService, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(commentCacheSyncService, "threadPoolTaskExecutor", threadPoolTaskExecutor);
        ReflectionTestUtils.setField(commentCacheSyncService, "commentCacheManager", commentCacheManager);

        commentOneLevelQueryService = new CommentOneLevelQueryService();
        ReflectionTestUtils.setField(commentOneLevelQueryService, "commentDOMapper", commentDOMapper);
        ReflectionTestUtils.setField(commentOneLevelQueryService, "keyValueRpcService", keyValueRpcService);
        ReflectionTestUtils.setField(commentOneLevelQueryService, "userRpcService", userRpcService);
        ReflectionTestUtils.setField(commentOneLevelQueryService, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(commentOneLevelQueryService, "threadPoolTaskExecutor", threadPoolTaskExecutor);
        ReflectionTestUtils.setField(commentOneLevelQueryService, "commentCacheManager", commentCacheManager);
        ReflectionTestUtils.setField(commentOneLevelQueryService, "commentCacheSyncService", commentCacheSyncService);

        commentService = new CommentServiceImpl();
        ReflectionTestUtils.setField(commentService, "commentOneLevelQueryService", commentOneLevelQueryService);

        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        lenient().when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().doAnswer(inv -> {
            Runnable task = inv.getArgument(0);
            task.run();
            return null;
        }).when(threadPoolTaskExecutor).execute(any(Runnable.class));
    }

    @AfterEach
    void tearDown() {
        clearLocalCache();
    }

    private CommentCacheManager getLocalCache() {
        return commentCacheManager;
    }

    private void clearLocalCache() {
        if (commentCacheManager != null) {
            commentCacheManager.clearAll();
        }
    }

    @Test
    void findCommentPageList_whenNewCommentAddedToZSet_shouldQueryNewCommentAndShowImmediately() {
        Long noteId = 100L;
        String totalKey = RedisKeyConstants.buildNoteCommentTotalKey(noteId);
        String zsetKey = RedisKeyConstants.buildCommentListKey(noteId);

        // 预置旧评论 1001、1002 在本地缓存中
        FindCommentItemRspVO c1 = FindCommentItemRspVO.builder()
                .commentId(1001L).userId(10L).nickname("用户1").content("旧评1")
                .likeTotal(3L).childCommentTotal(1L).heat(10.0).build();
        FindCommentItemRspVO c2 = FindCommentItemRspVO.builder()
                .commentId(1002L).userId(11L).nickname("用户2").content("旧评2")
                .likeTotal(1L).childCommentTotal(0L).heat(5.0).build();
        getLocalCache().put(1001L, JsonUtils.toJsonString(c1));
        getLocalCache().put(1002L, JsonUtils.toJsonString(c2));

        when(hashOperations.get(totalKey, RedisKeyConstants.FIELD_COMMENT_TOTAL)).thenReturn(3L);
        when(redisTemplate.hasKey(zsetKey)).thenReturn(true);
        // 新评论 1003 加入 ZSet，排在最后（score=0）
        Set<Object> zsetIds = new LinkedHashSet<>(List.of(1001L, 1002L, 1003L));
        when(zSetOperations.reverseRangeByScore(zsetKey, -Double.MAX_VALUE, Double.MAX_VALUE, 0L, 10L))
                .thenReturn(zsetIds);

        // 仅针对未命中本地缓存的 1003 执行 MGET，Redis 尚未缓存其详情 -> 返回 [null]
        String c3DetailKey = RedisKeyConstants.buildCommentDetailKey(1003L);
        when(valueOperations.multiGet(List.of(c3DetailKey)))
                .thenReturn(Collections.singletonList(null));

        // 计数管道返回旧评 1001、1002 的计数
        Map<Object, Object> count1001 = Map.of(
                RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, 1L,
                RedisKeyConstants.FIELD_LIKE_TOTAL, 3L);
        Map<Object, Object> count1002 = Map.of(
                RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, 0L,
                RedisKeyConstants.FIELD_LIKE_TOTAL, 1L);
        when(redisTemplate.executePipelined(any(SessionCallback.class)))
                .thenReturn(List.of(count1001, count1002));

        // DB 回源必须精确查询 [1003L]，绝不能因下标错位去查 1001L
        CommentDO c3Do = new CommentDO();
        c3Do.setId(1003L);
        c3Do.setNoteId(noteId);
        c3Do.setUserId(12L);
        c3Do.setContentUuid("uuid-1003");
        c3Do.setIsContentEmpty(false);
        c3Do.setLevel(CommentLevelEnum.ONE.getCode());
        c3Do.setLikeTotal(0L);
        c3Do.setChildCommentTotal(0L);
        c3Do.setFirstReplyCommentId(0L);
        c3Do.setHeat(0.0);
        c3Do.setCreateTime(LocalDateTime.now());
        when(commentDOMapper.selectByCommentIds(List.of(1003L))).thenReturn(List.of(c3Do));
        when(keyValueRpcService.batchFindCommentContent(eq(noteId), anyList())).thenReturn(List.of(
                FindCommentContentRspVO.builder().contentId("uuid-1003").content("刚发布的新评论").build()
        ));
        when(userRpcService.findByIds(List.of(12L))).thenReturn(List.of(
                FindUserByIdRspVO.builder().id(12L).nickName("新评用户").avatar("https://cdn.example.com/12.png").build()
        ));

        // 第一次刷新：应立即可见全部 3 条且无重复
        PageResponse<FindCommentItemRspVO> firstRsp = commentService.findCommentPageList(
                FindCommentPageListReqDTO.builder().noteId(noteId).pageNo(1).build());

        assertTrue(firstRsp.isSuccess());
        assertEquals(3L, firstRsp.getTotalCount());
        assertEquals(3, firstRsp.getData().size());
        assertEquals(List.of(1001L, 1002L, 1003L),
                firstRsp.getData().stream().map(FindCommentItemRspVO::getCommentId).toList());
        assertEquals("刚发布的新评论", firstRsp.getData().get(2).getContent());
        verify(commentDOMapper).selectByCommentIds(List.of(1003L));

        // 校验本地缓存已回填有效 JSON（非空串）
        String cachedC3 = getLocalCache().getIfPresent(1003L);
        assertNotNull(cachedC3);
        assertFalse(cachedC3.isBlank());

        // 第二次刷新：全部命中本地缓存，依然完整返回 3 条
        Map<Object, Object> count1003 = Map.of(
                RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, 0L,
                RedisKeyConstants.FIELD_LIKE_TOTAL, 0L);
        when(redisTemplate.executePipelined(any(SessionCallback.class)))
                .thenReturn(List.of(count1001, count1002, count1003));

        PageResponse<FindCommentItemRspVO> secondRsp = commentService.findCommentPageList(
                FindCommentPageListReqDTO.builder().noteId(noteId).pageNo(1).build());

        assertTrue(secondRsp.isSuccess());
        assertEquals(3, secondRsp.getData().size());
        assertEquals(List.of(1001L, 1002L, 1003L),
                secondRsp.getData().stream().map(FindCommentItemRspVO::getCommentId).toList());
    }

    @Test
    void findCommentPageList_whenPageTwoRequested_shouldPassOffsetAndPageSizeToZSet() {
        Long noteId = 101L;
        String totalKey = RedisKeyConstants.buildNoteCommentTotalKey(noteId);
        String zsetKey = RedisKeyConstants.buildCommentListKey(noteId);

        when(hashOperations.get(totalKey, RedisKeyConstants.FIELD_COMMENT_TOTAL)).thenReturn(25L);
        when(redisTemplate.hasKey(zsetKey)).thenReturn(true);
        when(zSetOperations.reverseRangeByScore(zsetKey, -Double.MAX_VALUE, Double.MAX_VALUE, 10L, 10L))
                .thenReturn(Collections.emptySet());

        PageResponse<FindCommentItemRspVO> rsp = commentService.findCommentPageList(
                FindCommentPageListReqDTO.builder().noteId(noteId).pageNo(2).build());

        assertTrue(rsp.isSuccess());
        assertEquals(2, rsp.getPageNo());
        verify(zSetOperations).reverseRangeByScore(zsetKey, -Double.MAX_VALUE, Double.MAX_VALUE, 10L, 10L);
    }

    @Test
    void findCommentPageList_whenDbMissesComment_shouldNotWriteEmptyStringIntoLocalCache() {
        Long noteId = 102L;
        String totalKey = RedisKeyConstants.buildNoteCommentTotalKey(noteId);
        String zsetKey = RedisKeyConstants.buildCommentListKey(noteId);

        when(hashOperations.get(totalKey, RedisKeyConstants.FIELD_COMMENT_TOTAL)).thenReturn(1L);
        when(redisTemplate.hasKey(zsetKey)).thenReturn(true);
        when(zSetOperations.reverseRangeByScore(zsetKey, -Double.MAX_VALUE, Double.MAX_VALUE, 0L, 10L))
                .thenReturn(new LinkedHashSet<>(List.of(2001L)));
        when(valueOperations.multiGet(List.of(RedisKeyConstants.buildCommentDetailKey(2001L))))
                .thenReturn(Collections.singletonList(null));
        when(commentDOMapper.selectByCommentIds(List.of(2001L))).thenReturn(Collections.emptyList());

        PageResponse<FindCommentItemRspVO> rsp = commentService.findCommentPageList(
                FindCommentPageListReqDTO.builder().noteId(noteId).pageNo(1).build());

        assertTrue(rsp.isSuccess());
        assertTrue(rsp.getData().isEmpty());
        // 本地缓存不得写入空字符串占位，保证后续请求可以正常回源
        assertNull(getLocalCache().getIfPresent(2001L));
        verify(keyValueRpcService, never()).batchFindCommentContent(anyLong(), anyList());
        verify(userRpcService, never()).findByIds(anyList());
    }

    @Test
    void findCommentPageList_whenAllHitLocalCache_shouldSortByHeatDescThenCommentIdDesc() {
        Long noteId = 103L;
        String totalKey = RedisKeyConstants.buildNoteCommentTotalKey(noteId);
        String zsetKey = RedisKeyConstants.buildCommentListKey(noteId);

        FindCommentItemRspVO lowOld = FindCommentItemRspVO.builder()
                .commentId(3001L).heat(0.0).likeTotal(0L).childCommentTotal(0L).build();
        FindCommentItemRspVO lowNew = FindCommentItemRspVO.builder()
                .commentId(3003L).heat(0.0).likeTotal(0L).childCommentTotal(0L).build();
        FindCommentItemRspVO high = FindCommentItemRspVO.builder()
                .commentId(3002L).heat(8.5).likeTotal(5L).childCommentTotal(1L).build();
        getLocalCache().put(3001L, JsonUtils.toJsonString(lowOld));
        getLocalCache().put(3002L, JsonUtils.toJsonString(high));
        getLocalCache().put(3003L, JsonUtils.toJsonString(lowNew));

        when(hashOperations.get(totalKey, RedisKeyConstants.FIELD_COMMENT_TOTAL)).thenReturn(3L);
        when(redisTemplate.hasKey(zsetKey)).thenReturn(true);
        when(zSetOperations.reverseRangeByScore(zsetKey, -Double.MAX_VALUE, Double.MAX_VALUE, 0L, 10L))
                .thenReturn(new LinkedHashSet<>(List.of(3001L, 3003L, 3002L)));
        Map<Object, Object> zeroCount = Map.of(
                RedisKeyConstants.FIELD_CHILD_COMMENT_TOTAL, 0L,
                RedisKeyConstants.FIELD_LIKE_TOTAL, 0L);
        when(redisTemplate.executePipelined(any(SessionCallback.class)))
                .thenReturn(List.of(zeroCount, zeroCount, zeroCount));

        PageResponse<FindCommentItemRspVO> rsp = commentService.findCommentPageList(
                FindCommentPageListReqDTO.builder().noteId(noteId).pageNo(1).build());

        assertTrue(rsp.isSuccess());
        assertEquals(List.of(3002L, 3003L, 3001L),
                rsp.getData().stream().map(FindCommentItemRspVO::getCommentId).toList());
    }
}
