package com.zzh.xiaohashu.note.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 话题表
 * </p>
 *
 * @author zzh
 * @since 2026-05-12
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_topic")
public class TopicDO implements Serializable {

    @TableId(type = IdType.AUTO) // 2. 主键自增策略
    private Long id;

    private String name;

    @TableField(fill = FieldFill.INSERT) // 3. 插入时自动填充创建时间
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE) // 4. 更新时自动填充更新时间
    private LocalDateTime updateTime;

    @TableLogic
    private Boolean isDeleted;
}
