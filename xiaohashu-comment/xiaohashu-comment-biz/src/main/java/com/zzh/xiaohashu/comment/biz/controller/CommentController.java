package com.zzh.xiaohashu.comment.biz.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.comment.biz.model.dto.*;
import com.zzh.xiaohashu.comment.biz.model.vo.FindChildCommentItemRspVO;
import com.zzh.xiaohashu.comment.biz.model.vo.FindCommentItemRspVO;
import com.zzh.xiaohashu.comment.biz.service.CommentService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/comment")
@Slf4j
public class CommentController {

    @Resource
    private CommentService commentService;

    @PostMapping("/publish")
    @ApiOperationLog(description = "发布评论")
    public Response<Void> publishComment(@Validated @RequestBody PublishCommentReqDTO publishCommentReqDTO) {
        return commentService.publishComment(publishCommentReqDTO);
    }

    @PostMapping("/list")
    @ApiOperationLog(description = "评论分页查询")
    public PageResponse<FindCommentItemRspVO> findCommentPageList(@Validated @RequestBody FindCommentPageListReqDTO findCommentPageListReqDTO) {
        return commentService.findCommentPageList(findCommentPageListReqDTO);
    }

    @PostMapping("/child/list")
    @ApiOperationLog(description = "二级评论分页查询")
    public PageResponse<FindChildCommentItemRspVO> findChildCommentPageList(@Validated @RequestBody FindChildCommentPageListReqDTO findChildCommentPageListReqDTO) {
        return commentService.findChildCommentPageList(findChildCommentPageListReqDTO);
    }

    @PostMapping("/like")
    @ApiOperationLog(description = "评论点赞")
    public Response<Void> likeComment(@Validated @RequestBody LikeCommentReqDTO likeCommentReqDTO) {
        return commentService.likeComment(likeCommentReqDTO);
    }

    @PostMapping("/unlike")
    @ApiOperationLog(description = "评论取消点赞")
    public Response<Void> unlikeComment(@Validated @RequestBody UnLikeCommentReqDTO unLikeCommentReqDTO) {
        return commentService.unlikeComment(unLikeCommentReqDTO);
    }

    @PostMapping("/delete")
    @ApiOperationLog(description = "删除评论")
    public Response<?> deleteComment(@Validated @RequestBody DeleteCommentReqDTO deleteCommentReqDTO) {
        return commentService.deleteComment(deleteCommentReqDTO);
    }
}
