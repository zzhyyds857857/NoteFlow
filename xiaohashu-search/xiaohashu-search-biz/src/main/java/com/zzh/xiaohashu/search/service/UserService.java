package com.zzh.xiaohashu.search.service;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.search.dto.RebuildUserDocumentReqDTO;
import com.zzh.xiaohashu.search.model.dto.SearchUserReqDTO;
import com.zzh.xiaohashu.search.model.vo.SearchUserRspVO;

/**
 * @author zzh
 * @description: 用户搜索业务
 * @date 2022/3/21
 */
public interface UserService {

    /**
     * 搜索用户
     * @param searchUserReqDTO
     * @return
     */
    PageResponse<SearchUserRspVO> searchUser(SearchUserReqDTO searchUserReqDTO);

    /**
     * 重建用户文档
     * @param rebuildUserDocumentReqDTO
     * @return
     */
    Response<Long> rebuildDocument(RebuildUserDocumentReqDTO rebuildUserDocumentReqDTO);
}
