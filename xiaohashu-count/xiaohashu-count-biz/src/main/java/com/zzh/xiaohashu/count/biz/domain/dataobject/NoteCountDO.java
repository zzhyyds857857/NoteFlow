package com.zzh.xiaohashu.count.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;

import lombok.*;

/**
 * <p>
 * 笔记计数表
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_note_count")
public class NoteCountDO implements Serializable {
    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 笔记ID
     */
    private Long noteId;

    /**
     * 获得点赞总数
     */
    private Long likeTotal;

    /**
     * 获得收藏总数
     */
    private Long collectTotal;

    /**
     * 被评论总数
     */
    private Long commentTotal;
}
