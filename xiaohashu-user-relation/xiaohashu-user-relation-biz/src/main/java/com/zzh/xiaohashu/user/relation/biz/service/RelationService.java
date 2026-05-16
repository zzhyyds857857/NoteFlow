package com.zzh.xiaohashu.user.relation.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FollowUserReqDTO;

public interface RelationService {

    /**
     *  关注用户
     * @param followUserReqDTO
     * @return
     */
    Response<Void> follow(FollowUserReqDTO followUserReqDTO);
}
