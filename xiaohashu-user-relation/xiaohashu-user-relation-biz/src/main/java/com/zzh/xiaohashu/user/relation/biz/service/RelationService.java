package com.zzh.xiaohashu.user.relation.biz.service;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FindFansListReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FindFollowingListReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FollowUserReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.dto.UnfollowUserReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.vo.FindFansUserRspVO;
import com.zzh.xiaohashu.user.relation.biz.model.vo.FindFollowingUserRspVO;

public interface RelationService {

    /**
     *  关注用户
     * @param followUserReqDTO
     * @return
     */
    Response<Void> follow(FollowUserReqDTO followUserReqDTO);

    /**
     * 取关用户
     * @param unfollowUserReqDTO
     * @return
     */
    Response<Void> unfollow(UnfollowUserReqDTO unfollowUserReqDTO);

    /**
     * 查询用户关注列表
     * @param findFollowingListReqDTO
     * @return
     */
    PageResponse<FindFollowingUserRspVO> findFollowingList(FindFollowingListReqDTO findFollowingListReqDTO);

    /**
     * 查询用户粉丝列表
     * @param findFansListReqDTO
     * @return
     */
    PageResponse<FindFansUserRspVO> findFansList(FindFansListReqDTO findFansListReqDTO);
}
