package com.zzh.xiaohashu.note.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.note.biz.model.dto.FindNoteDetailReqDTO;
import com.zzh.xiaohashu.note.biz.model.dto.PublishNoteReqDTO;
import com.zzh.xiaohashu.note.biz.model.vo.FindNoteDetailRspVO;

import java.util.concurrent.ExecutionException;

public interface NoteService {
    /**
     * 笔记发布
     * @param publishNoteReqDTO
     * @return
     */
    Response<?> publishNote(PublishNoteReqDTO publishNoteReqDTO);

    /**
     * 笔记详情
     * @param findNoteDetailReqDTO
     * @return
     */
    Response<FindNoteDetailRspVO> findNoteDetail(FindNoteDetailReqDTO findNoteDetailReqDTO) throws ExecutionException, InterruptedException;

}
