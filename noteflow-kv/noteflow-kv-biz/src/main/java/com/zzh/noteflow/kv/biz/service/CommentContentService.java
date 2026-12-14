package com.zzh.noteflow.kv.biz.service;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.kv.dto.req.BatchAddCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.req.BatchFindCommentContentReqDTO;
import com.zzh.noteflow.kv.dto.req.DeleteCommentContentReqDTO;

/**
 * @author zzh
 * @description: 评论内容存储业务
 * @date 2026/5/27 16:05
 */
public interface CommentContentService {
    /**
     * 批量添加评论内容
     * @param batchAddCommentContentReqDTO
     * @return
     */
    Response<?> batchAddCommentContent(BatchAddCommentContentReqDTO batchAddCommentContentReqDTO);

    /**
     * 批量查询评论内容
     * @param batchFindCommentContentReqDTO
     * @return
     */
    Response<?> batchFindCommentContent(BatchFindCommentContentReqDTO batchFindCommentContentReqDTO);

    /**
     * 删除评论内容
     * @param deleteCommentContentReqDTO
     * @return
     */
    Response<?> deleteCommentContent(DeleteCommentContentReqDTO deleteCommentContentReqDTO);
}
