package com.zzh.xiaohashu.note.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 笔记表
 * </p>
 *
 * @author zzh
 * @since 2026-05-12
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_note")
public class NoteDO implements Serializable {

    private Long id;

    private String title;

    private Boolean isContentEmpty;

    private Long creatorId;

    private Long topicId;

    private String topicName;

    private Boolean isTop;

    private Integer type;

    private String imgUris;

    private String videoUri;

    private Integer visible;

    @TableField(fill = FieldFill.INSERT) // 3. 插入时自动填充创建时间
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE) // 4. 更新时自动填充更新时间
    private LocalDateTime updateTime;

    private Integer status;

    private String contentUuid;
}
