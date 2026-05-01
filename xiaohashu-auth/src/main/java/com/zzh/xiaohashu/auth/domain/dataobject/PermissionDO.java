package com.zzh.xiaohashu.auth.domain.dataobject;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_permission") // 1. 映射数据库表名（请根据实际表名修改）
public class PermissionDO {
    
    @TableId(type = IdType.AUTO) // 2. 主键自增策略
    private Long id;

    private Long parentId;

    private String name;

    private Byte type;

    private String menuUrl;

    private String menuIcon;

    private Integer sort;

    private String permissionKey;

    private Byte status;

    @TableField(fill = FieldFill.INSERT) // 3. 插入时自动填充创建时间
    private Date createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE) // 4. 更新时自动填充更新时间
    private Date updateTime;

    @TableLogic // 5. 标记为逻辑删除字段
    private Boolean isDeleted;
}