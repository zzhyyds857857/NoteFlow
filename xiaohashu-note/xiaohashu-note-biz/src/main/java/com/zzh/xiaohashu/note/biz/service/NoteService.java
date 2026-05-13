package com.zzh.xiaohashu.note.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.note.biz.model.dto.PublishNoteReqDTO;

public interface NoteService {
    /**
     * 笔记发布
     * @param publishNoteReqDTO
     * @return
     */
    Response<?> publishNote(PublishNoteReqDTO publishNoteReqDTO);

}
