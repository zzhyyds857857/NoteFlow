package com.zzh.xiaohashu.user.relation.biz.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FindFansListReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FindFollowingListReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.dto.FollowUserReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.dto.UnfollowUserReqDTO;
import com.zzh.xiaohashu.user.relation.biz.model.vo.FindFansUserRspVO;
import com.zzh.xiaohashu.user.relation.biz.model.vo.FindFollowingUserRspVO;
import com.zzh.xiaohashu.user.relation.biz.service.RelationService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/relation")
@Slf4j
public class RelationController {
    @Resource
    private RelationService relationService;

    @PostMapping("/follow")
    @ApiOperationLog(description = "关注用户")
    public Response<Void> follow(@Validated @RequestBody FollowUserReqDTO followUserReqDTO) {
        return relationService.follow(followUserReqDTO);
    }

    @PostMapping("/unfollow")
    @ApiOperationLog(description = "取关用户")
    public Response<Void> unfollow(@Validated @RequestBody UnfollowUserReqDTO unfollowUserReqDTO) {
        return relationService.unfollow(unfollowUserReqDTO);
    }

    @PostMapping("/following/list")
    @ApiOperationLog(description = "查询用户关注列表")
    public PageResponse<FindFollowingUserRspVO> findFollowingList(@Validated @RequestBody FindFollowingListReqDTO findFollowingListReqDTO) {
        return relationService.findFollowingList(findFollowingListReqDTO);
    }

    @PostMapping("/fans/list")
    @ApiOperationLog(description = "查询用户粉丝列表")
    public PageResponse<FindFansUserRspVO> findFansList(@Validated @RequestBody FindFansListReqDTO findFansListReqDTO) {
        return relationService.findFansList(findFansListReqDTO);
    }
}
