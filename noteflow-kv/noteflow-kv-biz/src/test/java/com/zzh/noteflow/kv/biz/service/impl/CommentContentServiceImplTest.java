package com.zzh.noteflow.kv.biz.service.impl;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.kv.biz.domain.dataobject.CommentContentDO;
import com.zzh.noteflow.kv.biz.domain.dataobject.CommentContentPrimaryKey;
import com.zzh.noteflow.kv.biz.domain.repository.CommentContentRepository;
import com.zzh.noteflow.kv.dto.req.BatchAddCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.req.BatchFindCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.req.CommentContentReqDTO;
import com.zzh.noteflow.kv.dto.req.DeleteCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.req.FindCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.rsp.FindCommentContentRspVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.cassandra.core.CassandraBatchOperations;
import org.springframework.data.cassandra.core.CassandraTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CommentContentServiceImpl 零依赖单元测试：
 * 覆盖评论正文批量写入 Cassandra、批量查询年月/UUID 去重与映射转换、单条删除。
 */
@ExtendWith(MockitoExtension.class)
class CommentContentServiceImplTest {

    @Mock
    private CassandraTemplate cassandraTemplate;

    @Mock
    private CassandraBatchOperations batchOperations;

    @Mock
    private CommentContentRepository commentContentRepository;

    @InjectMocks
    private CommentContentServiceImpl commentContentService;

    @Test
    void batchAddCommentContent_shouldBuildCompositeKeysAndExecuteBatchInsert() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        when(cassandraTemplate.batchOps()).thenReturn(batchOperations);
        when(batchOperations.insert(any(Iterable.class))).thenReturn(batchOperations);

        Response<?> rsp = commentContentService.batchAddCommentContent(BatchAddCommentContentReqDTO.builder()
                .comments(List.of(
                        CommentContentReqDTO.builder().noteId(10L).yearMonth("2026-12").contentId(u1.toString()).content("评论1").build(),
                        CommentContentReqDTO.builder().noteId(10L).yearMonth("2026-12").contentId(u2.toString()).content("评论2").build()
                ))
                .build());

        assertTrue(rsp.isSuccess());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<CommentContentDO>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(batchOperations).insert(captor.capture());
        verify(batchOperations).execute();

        List<CommentContentDO> inserted = (List<CommentContentDO>) captor.getValue();
        assertEquals(2, inserted.size());
        assertEquals(u1, inserted.get(0).getPrimaryKey().getContentId());
        assertEquals("评论2", inserted.get(1).getContent());
    }

    @Test
    void batchFindAndDeleteCommentContent_shouldDeduplicateKeysAndMapResults() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();

        when(commentContentRepository.findByPrimaryKeyNoteIdAndPrimaryKeyYearMonthInAndPrimaryKeyContentIdIn(
                eq(99L), eq(List.of("2026-12")), eq(List.of(u1, u2))))
                .thenReturn(List.of(
                        CommentContentDO.builder()
                                .primaryKey(CommentContentPrimaryKey.builder().noteId(99L).yearMonth("2026-12").contentId(u1).build())
                                .content("第一条")
                                .build()
                ));

        Response<?> rsp = commentContentService.batchFindCommentContent(BatchFindCommentContentReqDTO.builder()
                .noteId(99L)
                .commentContentKeys(List.of(
                        FindCommentContentReqDTO.builder().yearMonth("2026-12").contentId(u1.toString()).build(),
                        FindCommentContentReqDTO.builder().yearMonth("2026-12").contentId(u2.toString()).build(),
                        FindCommentContentReqDTO.builder().yearMonth("2026-12").contentId(u1.toString()).build()
                ))
                .build());

        assertTrue(rsp.isSuccess());
        @SuppressWarnings("unchecked")
        List<FindCommentContentRspVO> data = (List<FindCommentContentRspVO>) rsp.getData();
        assertEquals(1, data.size());
        assertEquals(u1.toString(), data.get(0).getContentId());
        assertEquals("第一条", data.get(0).getContent());

        Response<?> delRsp = commentContentService.deleteCommentContent(DeleteCommentContentReqDTO.builder()
                .noteId(99L).yearMonth("2026-12").contentId(u1.toString()).build());
        assertTrue(delRsp.isSuccess());
        verify(commentContentRepository)
                .deleteByPrimaryKeyNoteIdAndPrimaryKeyYearMonthAndPrimaryKeyContentId(99L, "2026-12", u1);
    }
}
