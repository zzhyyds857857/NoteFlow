package com.zzh.xiaohashu.search.service;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.search.dto.RebuildNoteDocumentReqDTO;
import com.zzh.xiaohashu.search.model.dto.SearchNoteReqDTO;
import com.zzh.xiaohashu.search.model.vo.SearchNoteRspVO;

/**
 * @author zzh
 * @date 2022/3/21
 * @description: 笔记搜索业务
 */
public interface NoteService {

    /**
     * 搜索笔记
     * @param searchNoteReqDTO
     * @return
     */
    PageResponse<SearchNoteRspVO> searchNote(SearchNoteReqDTO searchNoteReqDTO);

    /**
     * 重建笔记文档
     * @param rebuildNoteDocumentReqDTO
     * @return
     */
    Response<Long> rebuildDocument(RebuildNoteDocumentReqDTO rebuildNoteDocumentReqDTO);

}
