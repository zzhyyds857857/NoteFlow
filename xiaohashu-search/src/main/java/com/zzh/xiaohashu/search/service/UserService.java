package com.zzh.xiaohashu.search.service;

import com.zzh.framework.common.response.PageResponse;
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
}
