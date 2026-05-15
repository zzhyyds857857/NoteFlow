package com.zzh.xiaohashu.note.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.note.biz.model.dto.DeleteNoteReqDTO;
import com.zzh.xiaohashu.note.biz.model.dto.FindNoteDetailReqDTO;
import com.zzh.xiaohashu.note.biz.model.dto.PublishNoteReqDTO;
import com.zzh.xiaohashu.note.biz.model.dto.UpdateNoteReqDTO;
import com.zzh.xiaohashu.note.biz.model.vo.FindNoteDetailRspVO;

import java.util.concurrent.ExecutionException;

public interface NoteService {
    /**
     * 笔记发布
     *
     * @param publishNoteReqDTO
     * @return
     */
    Response<Void> publishNote(PublishNoteReqDTO publishNoteReqDTO);

    /**
     * 笔记详情
     * @param findNoteDetailReqDTO
     * @return
     */
    Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqDTO findNoteDetailReqDTO) throws ExecutionException, InterruptedException;

    /**
     * 笔记更新
     * @param updateNoteReqDTO
     * @return
     */
    Response<Void> updateNote(UpdateNoteReqDTO updateNoteReqDTO);

    /**
     * 删除本地笔记缓存
     * @param noteId
     */
    void deleteNoteLocalCache(Long noteId);

    /**
     * 删除笔记
     * @param deleteNoteReqDTO
     * @return
     */
    Response<Void> deleteNote(DeleteNoteReqDTO deleteNoteReqDTO);
}
