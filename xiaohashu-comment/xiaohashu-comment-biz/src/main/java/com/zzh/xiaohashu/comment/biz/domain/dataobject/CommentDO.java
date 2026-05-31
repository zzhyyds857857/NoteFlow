package com.zzh.xiaohashu.comment.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 评论表
 * </p>
 *
 * @author zzh
 * @since 2026-05-27
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("t_comment")
public class CommentDO implements Serializable {
    /**
     * id
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 关联的笔记ID
     */
    private Long noteId;

    /**
     * 发布者用户ID
     */
    private Long userId;

    /**
     * 评论内容UUID
     */
    private String contentUuid;

    /**
     * 内容是否为空(0：不为空 1：为空)
     */
    private Boolean isContentEmpty;

    /**
     * 评论附加图片URL
     */
    private String imageUrl;

    /**
     * 级别(1：一级评论 2：二级评论)
     */
    private Integer level;

    /**
     * 评论被回复次数，仅一级评论需要
     */
    private Long replyTotal;

    /**
     * 评论被点赞次数
     */
    private Long likeTotal;

    /**
     * 父ID (若是对笔记的评论，则此字段存储笔记ID; 若是二级评论，则此字段存储一级评论的ID)
     */
    private Long parentId;

    /**
     * 回复哪个的评论 (0表示是对笔记的评论，若是对他人评论的回复，则存储回复评论的ID)
     */
    private Long replyCommentId;

    /**
     * 回复的哪个用户, 存储用户ID
     */
    private Long replyUserId;

    /**
     * 是否置顶(0：不置顶 1：置顶)
     */
    private Integer isTop;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 二级评论总数（只有一级评论才需要统计）
     */
    private Long childCommentTotal;

    /**
     * 一级评论的第一个回复的评论ID
     */
    private Long firstReplyCommentId;

    /**
     * 热度值
     */
    private Double heat;
}
