package com.zzh.noteflow.comment.biz.service.impl;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.comment.biz.model.dto.*;
import com.zzh.noteflow.comment.biz.model.vo.FindChildCommentItemRspVO;
import com.zzh.noteflow.comment.biz.model.vo.FindCommentItemRspVO;
import com.zzh.noteflow.comment.biz.service.CommentService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 评论服务门面实现：对外保持 CommentService 契约不变，按命令/一级查询/二级查询/点赞委托给对应领域服务。
 */
@Service
public class CommentServiceImpl implements CommentService {

    @Resource
    private CommentCommandService commentCommandService;
    @Resource
    private CommentOneLevelQueryService commentOneLevelQueryService;
    @Resource
    private CommentChildQueryService commentChildQueryService;
    @Resource
    private CommentLikeService commentLikeService;

    @Override
    public Response<Void> publishComment(PublishCommentReqDTO publishCommentReqDTO) {
        return commentCommandService.publishComment(publishCommentReqDTO);
    }

    @Override
    public PageResponse<FindCommentItemRspVO> findCommentPageList(FindCommentPageListReqDTO findCommentPageListReqDTO) {
        return commentOneLevelQueryService.findCommentPageList(findCommentPageListReqDTO);
    }

    @Override
    public PageResponse<FindChildCommentItemRspVO> findChildCommentPageList(FindChildCommentPageListReqDTO findChildCommentPageListReqDTO) {
        return commentChildQueryService.findChildCommentPageList(findChildCommentPageListReqDTO);
    }

    @Override
    public Response<Void> likeComment(LikeCommentReqDTO likeCommentReqDTO) {
        return commentLikeService.likeComment(likeCommentReqDTO);
    }

    @Override
    public Response<Void> unlikeComment(UnLikeCommentReqDTO unLikeCommentReqVO) {
        return commentLikeService.unlikeComment(unLikeCommentReqVO);
    }

    @Override
    public Response<Void> deleteComment(DeleteCommentReqDTO deleteCommentReqDTO) {
        return commentCommandService.deleteComment(deleteCommentReqDTO);
    }

    @Override
    public void deleteCommentLocalCache(Long commentId) {
        commentCommandService.deleteCommentLocalCache(commentId);
    }
}
