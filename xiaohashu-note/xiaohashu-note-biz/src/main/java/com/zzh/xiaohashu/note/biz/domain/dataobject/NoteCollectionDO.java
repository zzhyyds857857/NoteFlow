package com.zzh.xiaohashu.note.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 笔记收藏表
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_note_collection")
public class NoteCollectionDO implements Serializable {
    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 笔记ID
     */
    private Long noteId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 收藏状态(0：取消收藏 1：收藏)
     */
    private Integer status;
}
