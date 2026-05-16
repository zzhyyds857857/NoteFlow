package com.zzh.xiaohashu.user.relation.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 用户关注表
 * </p>
 *
 * @author zzh
 * @since 2026-05-15
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_following")
public class FollowingDO implements Serializable {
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
     * 关注的用户ID
     */
    private Long followingUserId;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
