package com.zzh.xiaohashu.comment.biz.service;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.comment.biz.model.dto.*;
import com.zzh.xiaohashu.comment.biz.model.vo.FindChildCommentItemRspVO;
import com.zzh.xiaohashu.comment.biz.model.vo.FindCommentItemRspVO;

public interface CommentService {
    /**
     * 发布评论
     * @param publishCommentReqDTO
     * @return
     */
    Response<Void> publishComment(PublishCommentReqDTO publishCommentReqDTO);

    /**
     * 评论列表分页查询
     * @param findCommentPageListReqDTO
     * @return
     */
    PageResponse<FindCommentItemRspVO> findCommentPageList(FindCommentPageListReqDTO findCommentPageListReqDTO);

    /**
     * 二级评论分页查询
     * @param findChildCommentPageListReqDTO
     * @return
     */
    PageResponse<FindChildCommentItemRspVO> findChildCommentPageList(FindChildCommentPageListReqDTO findChildCommentPageListReqDTO);

    /**
     * 评论点赞
     *
     * @param likeCommentReqDTO
     * @return
     */
    Response<Void> likeComment(LikeCommentReqDTO likeCommentReqDTO);

    /**
     * 取消评论点赞
     * @param unLikeCommentReqVO
     * @return
     */
    Response<Void> unlikeComment(UnLikeCommentReqDTO unLikeCommentReqVO);

    /**
     * 删除评论
     * @param deleteCommentReqDTO
     * @return
     */
    Response<Void> deleteComment(DeleteCommentReqDTO deleteCommentReqDTO);

    /**
     * 删除本地评论缓存
     * @param commentId
     */
    void deleteCommentLocalCache(Long commentId);
}
