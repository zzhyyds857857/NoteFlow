package com.zzh.xiaohashu.comment.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @date 2023/09/05
 * @description: 发布评论请求参数
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PublishCommentReqDTO {

    @NotNull(message = "笔记 ID 不能为空")
    private Long noteId;

    /**
     * 评论内容
     */
    private String content;

    /**
     * 评论图片链接
     */
    private String imageUrl;

    /**
     * 回复的哪个评论（评论 ID）
     */
    private Long replyCommentId;
}
