package com.zzh.noteflow.kv.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.kv.dto.req.AddNoteContentReqDTO;
import com.zzh.noteflow.kv.dto.req.DeleteNoteContentReqDTO;
import com.zzh.noteflow.kv.dto.req.FindNoteContentReqDTO;
import com.zzh.noteflow.kv.dto.rsp.FindNoteContentRspVO;

public interface NoteContentService {
    /**
     * 新增笔记内容
     *
     * @param addNoteContentReqDTO 请求参数
     * @return 响应结果
     */
    Response<Void> addNoteContent(AddNoteContentReqDTO addNoteContentReqDTO);

    /**
     * 查询笔记内容
     *
     * @param findNoteContentReqDTO 笔记内容查询参数
     * @return 笔记内容
     */
    Response<FindNoteContentRspVO> findNoteContent(FindNoteContentReqDTO findNoteContentReqDTO);

    /**
     * 删除笔记内容
     *
     * @param deleteNoteContentReqDTO 删除笔记内容请求参数
     * @return 响应结果
     */
    Response<Void> deleteNoteContent(DeleteNoteContentReqDTO deleteNoteContentReqDTO);
}
