package com.zzh.xiaohashu.user.relation.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 用户粉丝表
 * </p>
 *
 * @author zzh
 * @since 2026-05-15
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_fans")
public class FansDO implements Serializable {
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
     * 粉丝的用户ID
     */
    private Long fansUserId;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
