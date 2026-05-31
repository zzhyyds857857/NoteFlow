package com.zzh.xiaohashu.count.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 笔记计数表
 * </p>
 *
 * @author zzh
 * @since 2026-05-30
 */
@Getter
@Setter
@TableName("t_note_count")
public class NoteCountDO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 笔记ID
     */
    @TableField("note_id")
    private Long noteId;

    /**
     * 获得点赞总数
     */
    @TableField("like_total")
    private Long likeTotal;

    /**
     * 获得收藏总数
     */
    @TableField("collect_total")
    private Long collectTotal;

    /**
     * 被评论总数
     */
    @TableField("comment_total")
    private Long commentTotal;
}
