package com.zzh.xiaohashu.count.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;

import lombok.*;

/**
 * <p>
 * 用户计数表
 * </p>
 *
 * @author zzh
 * @since 2026-05-18
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_user_count")
public class UserCountDO implements Serializable {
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
     * 粉丝总数
     */
    private Long fansTotal;

    /**
     * 关注总数
     */
    private Long followingTotal;

    /**
     * 发布笔记总数
     */
    private Long noteTotal;

    /**
     * 获得点赞总数
     */
    private Long likeTotal;

    /**
     * 获得收藏总数
     */
    private Long collectTotal;
}
