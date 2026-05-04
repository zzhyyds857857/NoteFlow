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
@TableName("t_role") // 1. 映射数据库表名（请根据实际表名修改）
public class RoleDO {
    
    @TableId(type = IdType.AUTO) // 2. 主键自增策略
    private Long id;

    private String roleName;

    private String roleKey;

    private Integer status;

    private Integer sort;

    private String remark;

    @TableField(fill = FieldFill.INSERT) // 3. 插入时自动填充创建时间
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE) // 4. 更新时自动填充更新时间
    private LocalDateTime updateTime;

    @TableLogic // 5. 标记为逻辑删除字段
    private Boolean isDeleted;
}