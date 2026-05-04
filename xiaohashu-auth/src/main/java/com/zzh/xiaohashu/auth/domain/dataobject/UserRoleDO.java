package com.zzh.xiaohashu.auth.domain.dataobject;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_user_role_rel") // 1. 映射数据库表名
public class UserRoleDO {
    
    @TableId(type = IdType.AUTO) // 2. 主键自增
    private Long id;

    private Long userId;

    private Long roleId;

    @TableField(fill = FieldFill.INSERT) // 3. 插入时自动填充时间
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE) // 4. 更新时自动填充时间
    private LocalDateTime updateTime;

    @TableLogic // 5. 标记为逻辑删除字段
    private Boolean isDeleted;
}