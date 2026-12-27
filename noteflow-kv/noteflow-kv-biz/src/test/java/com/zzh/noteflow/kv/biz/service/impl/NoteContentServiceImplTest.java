package com.zzh.noteflow.kv.biz.service.impl;

import com.zzh.framework.common.exception.BizException;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.kv.biz.domain.dataobject.NoteContentDO;
import com.zzh.noteflow.kv.biz.domain.repository.NoteContentRepository;
import com.zzh.noteflow.kv.biz.enums.ResponseCodeEnum;
import com.zzh.noteflow.kv.dto.req.AddNoteContentReqDTO;
import com.zzh.noteflow.kv.dto.req.DeleteNoteContentReqDTO;
import com.zzh.noteflow.kv.dto.req.FindNoteContentReqDTO;
import com.zzh.noteflow.kv.dto.rsp.FindNoteContentRspVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * NoteContentServiceImpl 零依赖单元测试：
 * 覆盖笔记正文写入 Cassandra、命中查询、缺失抛 NOTE_CONTENT_NOT_FOUND 与按 UUID 删除。
 */
@ExtendWith(MockitoExtension.class)
class NoteContentServiceImplTest {

    @Mock
    private NoteContentRepository noteContentRepository;

    @InjectMocks
    private NoteContentServiceImpl noteContentService;

    @Test
    void addFindAndDeleteNoteContent_shouldDelegateToCassandraRepository() {
        UUID uuid = UUID.randomUUID();

        // 新增
        Response<Void> addRsp = noteContentService.addNoteContent(AddNoteContentReqDTO.builder()
                .uuid(uuid.toString())
                .content("正文内容测试")
                .build());
        assertTrue(addRsp.isSuccess());
        ArgumentCaptor<NoteContentDO> saveCaptor = ArgumentCaptor.forClass(NoteContentDO.class);
        verify(noteContentRepository).save(saveCaptor.capture());
        assertEquals(uuid, saveCaptor.getValue().getId());
        assertEquals("正文内容测试", saveCaptor.getValue().getContent());

        // 查询命中
        when(noteContentRepository.findById(uuid)).thenReturn(Optional.of(
                NoteContentDO.builder().id(uuid).content("正文内容测试").build()));
        Response<FindNoteContentRspVO> findRsp = noteContentService.findNoteContent(
                FindNoteContentReqDTO.builder().uuid(uuid.toString()).build());
        assertTrue(findRsp.isSuccess());
        assertEquals(uuid, findRsp.getData().getUuid());
        assertEquals("正文内容测试", findRsp.getData().getContent());

        // 删除
        Response<Void> delRsp = noteContentService.deleteNoteContent(
                DeleteNoteContentReqDTO.builder().uuid(uuid.toString()).build());
        assertTrue(delRsp.isSuccess());
        verify(noteContentRepository).deleteById(uuid);
    }

    @Test
    void findNoteContent_whenMissing_shouldThrowNotFound() {
        UUID missingId = UUID.randomUUID();
        when(noteContentRepository.findById(missingId)).thenReturn(Optional.empty());

        BizException ex = assertThrows(BizException.class, () -> noteContentService.findNoteContent(
                FindNoteContentReqDTO.builder().uuid(missingId.toString()).build()));

        assertEquals(ResponseCodeEnum.NOTE_CONTENT_NOT_FOUND.getErrorCode(), ex.getErrorCode());
    }
}
