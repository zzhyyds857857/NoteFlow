package com.zzh.noteflow.note.biz.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.framework.common.util.JsonUtils;
import com.zzh.noteflow.count.vo.FindNoteCountsByIdRspVO;
import com.zzh.noteflow.note.biz.constant.MQConstants;
import com.zzh.noteflow.note.biz.constant.RedisKeyConstants;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteCursorItemDO;
import com.zzh.noteflow.note.biz.domain.dataobject.NoteDO;
import com.zzh.noteflow.note.biz.domain.mapper.NoteCollectionDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.NoteLikeDOMapper;
import com.zzh.noteflow.note.biz.domain.mapper.TopicDOMapper;
import com.zzh.noteflow.note.biz.enums.NoteCollectLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteLikeLuaResultEnum;
import com.zzh.noteflow.note.biz.enums.NoteStatusEnum;
import com.zzh.noteflow.note.biz.enums.NoteTypeEnum;
import com.zzh.noteflow.note.biz.enums.NoteVisibleEnum;
import com.zzh.noteflow.note.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.note.biz.model.dto.FindNoteIsLikedAndCollectedReqDTO;
import com.zzh.noteflow.note.biz.model.dto.FindPublishedNoteListReqDTO;
import com.zzh.noteflow.note.biz.model.dto.PublishNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.UpdateNoteReqDTO;
import com.zzh.noteflow.note.biz.model.dto.UpdateNoteVisibleOnlyMeReqDTO;
import com.zzh.noteflow.note.biz.model.vo.FindNoteIsLikedAndCollectedRspVO;
import com.zzh.noteflow.note.biz.model.vo.FindPublishedNoteListRspVO;
import com.zzh.noteflow.note.biz.model.vo.NoteItemRspVO;
import com.zzh.noteflow.note.biz.rpc.CountRpcService;
import com.zzh.noteflow.note.biz.rpc.DistributedIdGeneratorRpcService;
import com.zzh.noteflow.note.biz.rpc.KeyValueRpcService;
import com.zzh.noteflow.note.biz.rpc.UserRpcService;
import com.zzh.noteflow.user.dto.resp.FindUserByIdRspVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.messaging.Message;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * NoteServiceImpl 核心单元测试：
 * 1. publishNote 事务消息本地回滚/提交行为；
 * 2. updateNote 允许不传 topicId，传入不存在 topicId 仍抛 TOPIC_NOT_FOUND；
 * 3. findPublishedNoteList 作者本人直查 DB（含私密笔记）且不读写公开缓存，他人仅看公开笔记并读写公开缓存；
 * 4. visibleOnlyMe 同步清理笔记详情与个人主页公开列表缓存并发送延时双删 MQ。
 */
@ExtendWith(MockitoExtension.class)
class NoteServiceImplTest {

    @Mock
    private DistributedIdGeneratorRpcService distributedIdGeneratorRpcService;

    @Mock
    private KeyValueRpcService keyValueRpcService;

    @Mock
    private TopicDOMapper topicDOMapper;

    @Mock
    private NoteDOMapper noteDOMapper;

    @Mock
    private NoteCollectionDOMapper noteCollectionDOMapper;

    @Mock
    private NoteLikeDOMapper noteLikeDOMapper;

    @Mock
    private UserRpcService userRpcService;

    @Mock
    private CountRpcService countRpcService;

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private ZSetOperations<String, String> zSetOperations;

    @Mock
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    private NoteLikeFilterHelper noteLikeFilterHelper;
    private NoteCommandService noteCommandService;
    private NoteQueryService noteQueryService;
    private NoteServiceImpl noteService;

    @BeforeAll
    static void initStatics() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        JsonUtils.init(mapper);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), NoteDO.class);
    }

    @BeforeEach
    void setUp() {
        LoginUserContextHolder.setUserId(104L);

        noteLikeFilterHelper = new NoteLikeFilterHelper();
        ReflectionTestUtils.setField(noteLikeFilterHelper, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(noteLikeFilterHelper, "threadPoolTaskExecutor", threadPoolTaskExecutor);
        ReflectionTestUtils.setField(noteLikeFilterHelper, "likeCheck", "bloom");

        noteCommandService = new NoteCommandService();
        ReflectionTestUtils.setField(noteCommandService, "distributedIdGeneratorRpcService", distributedIdGeneratorRpcService);
        ReflectionTestUtils.setField(noteCommandService, "keyValueRpcService", keyValueRpcService);
        ReflectionTestUtils.setField(noteCommandService, "topicDOMapper", topicDOMapper);
        ReflectionTestUtils.setField(noteCommandService, "noteDOMapper", noteDOMapper);
        ReflectionTestUtils.setField(noteCommandService, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(noteCommandService, "rocketMQTemplate", rocketMQTemplate);

        noteQueryService = new NoteQueryService();
        ReflectionTestUtils.setField(noteQueryService, "noteDOMapper", noteDOMapper);
        ReflectionTestUtils.setField(noteQueryService, "noteCollectionDOMapper", noteCollectionDOMapper);
        ReflectionTestUtils.setField(noteQueryService, "noteLikeDOMapper", noteLikeDOMapper);
        ReflectionTestUtils.setField(noteQueryService, "userRpcService", userRpcService);
        ReflectionTestUtils.setField(noteQueryService, "countRpcService", countRpcService);
        ReflectionTestUtils.setField(noteQueryService, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(noteQueryService, "threadPoolTaskExecutor", threadPoolTaskExecutor);
        ReflectionTestUtils.setField(noteQueryService, "noteLikeFilterHelper", noteLikeFilterHelper);

        noteService = new NoteServiceImpl();
        ReflectionTestUtils.setField(noteService, "noteCommandService", noteCommandService);
        ReflectionTestUtils.setField(noteService, "noteQueryService", noteQueryService);

        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
        lenient().doAnswer(inv -> {
            Runnable task = inv.getArgument(0);
            task.run();
            return null;
        }).when(threadPoolTaskExecutor).execute(any(Runnable.class));
        lenient().when(threadPoolTaskExecutor.submit(any(Runnable.class))).thenAnswer(inv -> {
            Runnable task = inv.getArgument(0);
            task.run();
            return null;
        });
    }

    @AfterEach
    void tearDown() {
        LoginUserContextHolder.remove();
    }

    @Test
    void publishNote_whenLocalTransactionRollback_shouldThrowNotePublishFail() {
        when(distributedIdGeneratorRpcService.getSnowflakeId()).thenReturn("2100000000000009999");
        when(topicDOMapper.selectNameByPrimaryKey(1L)).thenReturn("技术分享");

        TransactionSendResult rollbackResult = new TransactionSendResult();
        rollbackResult.setLocalTransactionState(LocalTransactionState.ROLLBACK_MESSAGE);
        when(rocketMQTemplate.sendMessageInTransaction(eq(MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION), any(Message.class), isNull()))
                .thenReturn(rollbackResult);

        PublishNoteReqDTO req = PublishNoteReqDTO.builder()
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("事务回滚测试")
                .content("带正文的笔记走事务消息")
                .topicId(1L)
                .build();

        BizException ex = assertThrows(BizException.class, () -> noteService.publishNote(req));
        assertEquals(ResponseCodeEnum.NOTE_PUBLISH_FAIL.getErrorCode(), ex.getErrorCode());
    }

    @Test
    void publishNote_whenLocalTransactionCommit_shouldReturnSuccess() {
        when(distributedIdGeneratorRpcService.getSnowflakeId()).thenReturn("2100000000000009998");
        when(topicDOMapper.selectNameByPrimaryKey(1L)).thenReturn("技术分享");

        TransactionSendResult commitResult = new TransactionSendResult();
        commitResult.setLocalTransactionState(LocalTransactionState.COMMIT_MESSAGE);
        when(rocketMQTemplate.sendMessageInTransaction(eq(MQConstants.TOPIC_PUBLISH_NOTE_TRANSACTION), any(Message.class), isNull()))
                .thenReturn(commitResult);

        PublishNoteReqDTO req = PublishNoteReqDTO.builder()
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("事务提交测试")
                .content("带正文的笔记走事务消息")
                .topicId(1L)
                .build();

        Response<Void> rsp = noteService.publishNote(req);
        assertTrue(rsp.isSuccess());
    }

    @Test
    void updateNote_whenTopicIdIsNull_shouldSucceedWithoutTopicValidation() {
        Long noteId = 20001L;
        NoteDO existing = NoteDO.builder()
                .id(noteId)
                .creatorId(104L)
                .status(NoteStatusEnum.NORMAL.getCode())
                .contentUuid("uuid-20001")
                .build();
        when(noteDOMapper.selectById(noteId)).thenReturn(existing);
        when(keyValueRpcService.saveNoteContent("uuid-20001", "更新后的正文")).thenReturn(true);

        UpdateNoteReqDTO req = UpdateNoteReqDTO.builder()
                .id(noteId)
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/new.png"))
                .title("无话题更新标题")
                .content("更新后的正文")
                .topicId(null)
                .build();

        Response<Void> rsp = noteService.updateNote(req);

        assertTrue(rsp.isSuccess());
        verify(topicDOMapper, never()).selectNameByPrimaryKey(anyLong());
        ArgumentCaptor<NoteDO> noteCaptor = ArgumentCaptor.forClass(NoteDO.class);
        verify(noteDOMapper).updateById(noteCaptor.capture());
        assertEquals("uuid-20001", noteCaptor.getValue().getContentUuid());
        verify(keyValueRpcService).saveNoteContent("uuid-20001", "更新后的正文");
    }

    @Test
    void updateNote_whenEmptyNoteUpdatedWithContent_shouldGenerateAndPersistContentUuid() {
        Long noteId = 20003L;
        NoteDO existing = NoteDO.builder()
                .id(noteId)
                .creatorId(104L)
                .status(NoteStatusEnum.NORMAL.getCode())
                .contentUuid(null)
                .isContentEmpty(true)
                .build();
        when(noteDOMapper.selectById(noteId)).thenReturn(existing);
        when(keyValueRpcService.saveNoteContent(anyString(), eq("新增的正文内容"))).thenReturn(true);

        UpdateNoteReqDTO req = UpdateNoteReqDTO.builder()
                .id(noteId)
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("无正文改有正文")
                .content("新增的正文内容")
                .topicId(null)
                .build();

        Response<Void> rsp = noteService.updateNote(req);

        assertTrue(rsp.isSuccess());
        ArgumentCaptor<NoteDO> noteCaptor = ArgumentCaptor.forClass(NoteDO.class);
        verify(noteDOMapper).updateById(noteCaptor.capture());
        String persistedUuid = noteCaptor.getValue().getContentUuid();
        assertNotNull(persistedUuid);
        assertFalse(persistedUuid.isBlank());
        assertEquals(Boolean.FALSE, noteCaptor.getValue().getIsContentEmpty());
        verify(keyValueRpcService).saveNoteContent(persistedUuid, "新增的正文内容");
    }

    @Test
    void updateNote_whenEmptyNoteRemainsEmpty_shouldSkipDeleteNoteContent() {
        Long noteId = 20004L;
        NoteDO existing = NoteDO.builder()
                .id(noteId)
                .creatorId(104L)
                .status(NoteStatusEnum.NORMAL.getCode())
                .contentUuid(null)
                .isContentEmpty(true)
                .build();
        when(noteDOMapper.selectById(noteId)).thenReturn(existing);

        UpdateNoteReqDTO req = UpdateNoteReqDTO.builder()
                .id(noteId)
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("仍为无正文")
                .content(null)
                .topicId(null)
                .build();

        Response<Void> rsp = noteService.updateNote(req);

        assertTrue(rsp.isSuccess());
        verify(keyValueRpcService, never()).deleteNoteContent(any());
        verify(keyValueRpcService, never()).saveNoteContent(any(), any());
    }

    @Test
    void updateNote_whenTopicIdProvidedButNotFound_shouldThrowTopicNotFound() {
        Long noteId = 20002L;
        NoteDO existing = NoteDO.builder()
                .id(noteId)
                .creatorId(104L)
                .status(NoteStatusEnum.NORMAL.getCode())
                .build();
        when(noteDOMapper.selectById(noteId)).thenReturn(existing);
        when(topicDOMapper.selectNameByPrimaryKey(999L)).thenReturn(null);

        UpdateNoteReqDTO req = UpdateNoteReqDTO.builder()
                .id(noteId)
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/1.png"))
                .title("非法话题更新")
                .content("正文")
                .topicId(999L)
                .build();

        BizException ex = assertThrows(BizException.class, () -> noteService.updateNote(req));
        assertEquals(ResponseCodeEnum.TOPIC_NOT_FOUND.getErrorCode(), ex.getErrorCode());
        verify(noteDOMapper, never()).updateById(any(NoteDO.class));
    }

    @Test
    void findPublishedNoteList_whenAuthorQueriesOwnProfile_shouldIncludePrivateAndNeverTouchPublicCache() {
        Long authorId = 104L;
        LoginUserContextHolder.setUserId(authorId);

        NoteDO publicNote = NoteDO.builder()
                .id(30002L).creatorId(authorId).title("公开笔记").type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris("https://cdn.example.com/pub.png").visible(NoteVisibleEnum.PUBLIC.getCode()).build();
        NoteDO privateNote = NoteDO.builder()
                .id(30001L).creatorId(authorId).title("仅自己可见笔记").type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris("https://cdn.example.com/priv.png").visible(NoteVisibleEnum.PRIVATE.getCode()).build();

        when(noteDOMapper.selectPublishedNoteListByUserIdAndCursor(authorId, null, true))
                .thenReturn(List.of(publicNote, privateNote));
        when(userRpcService.findById(authorId)).thenReturn(
                FindUserByIdRspVO.builder().id(authorId).nickName("作者").avatar("https://cdn.example.com/u.png").build());
        when(countRpcService.findByNoteIds(List.of(30002L, 30001L))).thenReturn(List.of(
                FindNoteCountsByIdRspVO.builder().noteId(30002L).likeTotal(3L).build(),
                FindNoteCountsByIdRspVO.builder().noteId(30001L).likeTotal(0L).build()
        ));
        // 模拟布隆返回均未点赞：[1, 0, 0]
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq(30002L), eq(30001L)))
                .thenReturn(List.of(1L, 0L, 0L));

        Response<FindPublishedNoteListRspVO> rsp = noteService.findPublishedNoteList(
                FindPublishedNoteListReqDTO.builder().userId(authorId).cursor(null).build());

        assertTrue(rsp.isSuccess());
        assertNotNull(rsp.getData());
        assertEquals(2, rsp.getData().getNotes().size());
        assertEquals(List.of(30002L, 30001L),
                rsp.getData().getNotes().stream().map(NoteItemRspVO::getNoteId).toList());
        assertEquals(List.of(NoteVisibleEnum.PUBLIC.getCode(), NoteVisibleEnum.PRIVATE.getCode()),
                rsp.getData().getNotes().stream().map(NoteItemRspVO::getVisible).toList());
        assertEquals(30001L, rsp.getData().getNextCursor());

        // 严格校验：作者查自己主页绝不读、也绝不写共享公开列表 Redis 缓存
        verify(valueOperations, never()).get(RedisKeyConstants.buildPublishedNoteListKey(authorId));
        verify(valueOperations, never()).set(eq(RedisKeyConstants.buildPublishedNoteListKey(authorId)), anyString(), anyLong(), any(TimeUnit.class));
    }

    @Test
    void findPublishedNoteList_whenVisitorQueriesFirstPageCacheMiss_shouldQueryPublicOnlyAndWritePublicCache() throws Exception {
        Long authorId = 104L;
        Long visitorId = 205L;
        LoginUserContextHolder.setUserId(visitorId);
        String publicCacheKey = RedisKeyConstants.buildPublishedNoteListKey(authorId);

        when(valueOperations.get(publicCacheKey)).thenReturn(null);
        NoteDO publicNote = NoteDO.builder()
                .id(30002L).creatorId(authorId).title("公开笔记").type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris("https://cdn.example.com/pub.png").visible(NoteVisibleEnum.PUBLIC.getCode()).build();
        when(noteDOMapper.selectPublishedNoteListByUserIdAndCursor(authorId, null, false))
                .thenReturn(List.of(publicNote));
        when(userRpcService.findById(authorId)).thenReturn(
                FindUserByIdRspVO.builder().id(authorId).nickName("作者").avatar("https://cdn.example.com/u.png").build());
        when(countRpcService.findByNoteIds(List.of(30002L))).thenReturn(List.of(
                FindNoteCountsByIdRspVO.builder().noteId(30002L).likeTotal(5L).build()
        ));
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq(30002L)))
                .thenReturn(List.of(1L, 0L));

        Response<FindPublishedNoteListRspVO> rsp = noteService.findPublishedNoteList(
                FindPublishedNoteListReqDTO.builder().userId(authorId).cursor(null).build());

        assertTrue(rsp.isSuccess());
        assertEquals(1, rsp.getData().getNotes().size());
        assertEquals(30002L, rsp.getData().getNotes().get(0).getNoteId());
        assertEquals(NoteVisibleEnum.PUBLIC.getCode(), rsp.getData().getNotes().get(0).getVisible());

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(eq(publicCacheKey), jsonCaptor.capture(), anyLong(), eq(TimeUnit.SECONDS));
        List<NoteItemRspVO> cachedList = JsonUtils.parseList(jsonCaptor.getValue(), NoteItemRspVO.class);
        assertEquals(1, cachedList.size());
        assertEquals(Boolean.FALSE, cachedList.get(0).getIsLiked());
    }

    @Test
    void visibleOnlyMe_shouldDeleteNoteDetailAndPublishedNoteListCacheAndSendDelayMq() {
        Long noteId = 30005L;
        Long authorId = 104L;
        LoginUserContextHolder.setUserId(authorId);

        when(noteDOMapper.selectById(noteId)).thenReturn(NoteDO.builder().id(noteId).creatorId(authorId).build());
        when(noteDOMapper.update(any(NoteDO.class), any())).thenReturn(1);

        Response<Void> rsp = noteService.visibleOnlyMe(UpdateNoteVisibleOnlyMeReqDTO.builder().id(noteId).build());

        assertTrue(rsp.isSuccess());
        verify(redisTemplate).delete(Arrays.asList(
                RedisKeyConstants.buildNoteDetailKey(noteId),
                RedisKeyConstants.buildPublishedNoteListKey(authorId)
        ));
        verify(rocketMQTemplate).asyncSend(
                eq(MQConstants.TOPIC_DELAY_DELETE_NOTE_REDIS_CACHE),
                any(Message.class),
                any(SendCallback.class),
                eq(3000L),
                eq(1));
        verify(rocketMQTemplate).syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
    }

    @Test
    void visiblePublic_shouldUpdateVisibleToPublicAndEvictDetailAndPublishedListCache() {
        Long noteId = 30006L;
        Long authorId = 104L;
        LoginUserContextHolder.setUserId(authorId);

        when(noteDOMapper.selectById(noteId)).thenReturn(
                NoteDO.builder().id(noteId).creatorId(authorId).visible(NoteVisibleEnum.PRIVATE.getCode()).build());
        when(noteDOMapper.update(any(NoteDO.class), any())).thenReturn(1);

        Response<Void> rsp = noteService.visiblePublic(UpdateNoteVisibleOnlyMeReqDTO.builder().id(noteId).build());

        assertTrue(rsp.isSuccess());
        ArgumentCaptor<NoteDO> doCaptor = ArgumentCaptor.forClass(NoteDO.class);
        verify(noteDOMapper).update(doCaptor.capture(), any());
        assertEquals(NoteVisibleEnum.PUBLIC.getCode(), doCaptor.getValue().getVisible());
        verify(redisTemplate).delete(Arrays.asList(
                RedisKeyConstants.buildNoteDetailKey(noteId),
                RedisKeyConstants.buildPublishedNoteListKey(authorId)
        ));
        verify(rocketMQTemplate).syncSend(MQConstants.TOPIC_DELETE_NOTE_LOCAL_CACHE, noteId);
    }

    @Test
    void updateNote_whenVisibleProvided_shouldPersistVisibleAndClearPublishedListCache() {
        Long noteId = 30007L;
        Long authorId = 104L;
        LoginUserContextHolder.setUserId(authorId);
        when(noteDOMapper.selectById(noteId)).thenReturn(NoteDO.builder()
                .id(noteId)
                .creatorId(authorId)
                .status(NoteStatusEnum.NORMAL.getCode())
                .visible(NoteVisibleEnum.PRIVATE.getCode())
                .contentUuid("uuid-30007")
                .build());
        when(keyValueRpcService.saveNoteContent("uuid-30007", "公开正文")).thenReturn(true);

        Response<Void> rsp = noteService.updateNote(UpdateNoteReqDTO.builder()
                .id(noteId)
                .type(NoteTypeEnum.IMAGE_TEXT.getCode())
                .imgUris(List.of("https://cdn.example.com/p.png"))
                .title("恢复公开标题")
                .content("公开正文")
                .visible(NoteVisibleEnum.PUBLIC.getCode())
                .build());

        assertTrue(rsp.isSuccess());
        ArgumentCaptor<NoteDO> doCaptor = ArgumentCaptor.forClass(NoteDO.class);
        verify(noteDOMapper).updateById(doCaptor.capture());
        assertEquals(NoteVisibleEnum.PUBLIC.getCode(), doCaptor.getValue().getVisible());
        verify(redisTemplate).delete(Arrays.asList(
                RedisKeyConstants.buildNoteDetailKey(noteId),
                RedisKeyConstants.buildPublishedNoteListKey(authorId)
        ));
    }

    @Test
    void findCollectedNoteList_shouldHydrateMultipleAuthorsAndReturnNullCursorOnLastPage() {
        LoginUserContextHolder.setUserId(104L);
        List<NoteCursorItemDO> rows = List.of(
                NoteCursorItemDO.builder()
                        .cursorId(88L).id(5001L).creatorId(201L).type(0).title("收藏笔记A")
                        .imgUris("https://cdn.example.com/a1.jpg,https://cdn.example.com/a2.jpg").visible(0).build(),
                NoteCursorItemDO.builder()
                        .cursorId(66L).id(5002L).creatorId(202L).type(1).title("收藏视频B")
                        .videoUri("https://cdn.example.com/b.mp4").visible(0).build()
        );
        when(noteCollectionDOMapper.selectCollectedNoteListByUserIdAndCursor(105L, null, 104L)).thenReturn(rows);
        when(userRpcService.findByIds(List.of(201L, 202L))).thenReturn(List.of(
                FindUserByIdRspVO.builder().id(201L).nickName("作者甲").avatar("a.png").build(),
                FindUserByIdRspVO.builder().id(202L).nickName("作者乙").avatar("b.png").build()
        ));
        when(countRpcService.findByNoteIds(List.of(5001L, 5002L))).thenReturn(List.of(
                FindNoteCountsByIdRspVO.builder().noteId(5001L).likeTotal(18L).build(),
                FindNoteCountsByIdRspVO.builder().noteId(5002L).likeTotal(5L).build()
        ));
        when(redisTemplate.execute(any(RedisScript.class), anyList(), eq(5001L), eq(5002L)))
                .thenReturn(List.of(1L, 0L, 0L));

        Response<FindPublishedNoteListRspVO> rsp = noteService.findCollectedNoteList(
                FindPublishedNoteListReqDTO.builder().userId(105L).build());

        assertTrue(rsp.isSuccess());
        assertNotNull(rsp.getData());
        assertEquals(2, rsp.getData().getNotes().size());
        assertEquals("作者甲", rsp.getData().getNotes().get(0).getNickname());
        assertEquals("https://cdn.example.com/a1.jpg", rsp.getData().getNotes().get(0).getCover());
        assertEquals("18", rsp.getData().getNotes().get(0).getLikeTotal());
        assertEquals("作者乙", rsp.getData().getNotes().get(1).getNickname());
        assertNull(rsp.getData().getNextCursor());
    }

    @Test
    void findLikedNoteList_whenFullPage20_shouldReturnMinimumCursorIdAsNextCursor() {
        LoginUserContextHolder.remove();
        List<NoteCursorItemDO> rows = java.util.stream.LongStream.rangeClosed(1, 20)
                .mapToObj(i -> NoteCursorItemDO.builder()
                        .cursorId(1000L - i)
                        .id(9000L + i)
                        .creatorId(301L)
                        .type(0)
                        .title("赞过笔记" + i)
                        .visible(0)
                        .build())
                .toList();
        when(noteLikeDOMapper.selectLikedNoteListByUserIdAndCursor(104L, 2000L, null)).thenReturn(rows);
        when(userRpcService.findByIds(List.of(301L))).thenReturn(List.of(
                FindUserByIdRspVO.builder().id(301L).nickName("大V").avatar("v.png").build()
        ));
        when(countRpcService.findByNoteIds(anyList())).thenReturn(List.of());

        Response<FindPublishedNoteListRspVO> rsp = noteService.findLikedNoteList(
                FindPublishedNoteListReqDTO.builder().userId(104L).cursor(2000L).build());

        assertTrue(rsp.isSuccess());
        assertEquals(20, rsp.getData().getNotes().size());
        assertEquals(980L, rsp.getData().getNextCursor());
    }

    @Test
    void isLikedAndCollectedData_whenZSetHits_shouldReturnTrueWithoutQueryingDb() {
        Long userId = 104L;
        Long noteId = 60001L;
        LoginUserContextHolder.setUserId(userId);

        when(redisTemplate.execute(any(RedisScript.class), eq(List.of(RedisKeyConstants.buildBloomUserNoteLikeListKey(userId))), eq(noteId)))
                .thenReturn(NoteLikeLuaResultEnum.NOTE_LIKED.getCode());
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of(RedisKeyConstants.buildBloomUserNoteCollectListKey(userId))), eq(noteId)))
                .thenReturn(NoteCollectLuaResultEnum.NOTE_COLLECTED.getCode());
        when(zSetOperations.score(RedisKeyConstants.buildUserNoteLikeZSetKey(userId), noteId)).thenReturn(1735372800.0);
        when(zSetOperations.score(RedisKeyConstants.buildUserNoteCollectZSetKey(userId), noteId)).thenReturn(1735372800.0);

        Response<FindNoteIsLikedAndCollectedRspVO> rsp = noteService.isLikedAndCollectedData(
                FindNoteIsLikedAndCollectedReqDTO.builder().noteId(noteId).build());

        assertTrue(rsp.isSuccess());
        assertEquals(Boolean.TRUE, rsp.getData().getIsLiked());
        assertEquals(Boolean.TRUE, rsp.getData().getIsCollected());
        // ZSet 命中后绝不穿透查询 MySQL
        verify(noteLikeDOMapper, never()).selectCount(any());
        verify(noteCollectionDOMapper, never()).selectCount(any());
    }
}
