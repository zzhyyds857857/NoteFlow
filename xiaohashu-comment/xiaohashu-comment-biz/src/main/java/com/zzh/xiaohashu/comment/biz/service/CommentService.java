package com.zzh.xiaohashu.comment.biz.service;

import com.zzh.framework.common.response.PageResponse;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.comment.biz.model.dto.FindChildCommentPageListReqDTO;
import com.zzh.xiaohashu.comment.biz.model.dto.FindCommentPageListReqDTO;
import com.zzh.xiaohashu.comment.biz.model.dto.PublishCommentReqDTO;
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
}
