package com.zzh.xiaohashu.comment.biz.model.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CommentBO {
    /**
     * 评论 ID
     */
    private Long id;

    /**
     * 笔记 ID
     */
    private Long noteId;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 内容 UUID
     */
    private String contentUuid;

    /**
     * 内容
     */
    private String content;

    /**
     * 内容是否为空
     */
    private Boolean isContentEmpty;

    /**
     * 图片 URL
     */
    private String imageUrl;

    /**
     * 层级
     */
    private Integer level;

    /**
     * 回复总数
     */
    private Long replyTotal;

    /**
     * 点赞总数
     */
    private Long likeTotal;

    /**
     * 父级 ID
     */
    private Long parentId;

    /**
     * 回复评论 ID
     */
    private Long replyCommentId;

    /**
     * 回复用户 ID
     */
    private Long replyUserId;

    /**
     * 是否置顶
     */
    private Boolean isTop;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 子评论数
     */
    private Long childCommentTotal;
}
