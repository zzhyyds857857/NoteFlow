package com.zzh.xiaohashu.count.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.count.dto.FindNoteCountsByIdsReqDTO;
import com.zzh.xiaohashu.count.vo.FindNoteCountsByIdRspVO;

import java.util.List;

/**
 * 笔记计数业务
 *
 * @author zzh
 * @date 2021/08/05
 */
public interface NoteCountService {

    /**
     * 批量查询笔记计数
     * @param findNoteCountsByIdsReqDTO
     * @return
     */
    Response<List<FindNoteCountsByIdRspVO>> findNotesCountData(FindNoteCountsByIdsReqDTO findNoteCountsByIdsReqDTO);
}
