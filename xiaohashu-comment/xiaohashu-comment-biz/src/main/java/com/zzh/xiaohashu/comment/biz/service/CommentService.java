package com.zzh.xiaohashu.comment.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.comment.biz.model.dto.PublishCommentReqDTO;

public interface CommentService {
    /**
     * 发布评论
     * @param publishCommentReqDTO
     * @return
     */
    Response<Void> publishComment(PublishCommentReqDTO publishCommentReqDTO);
}
