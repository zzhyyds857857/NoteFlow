package com.zzh.xiaohashu.note.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.*;

import java.io.Serializable;
import java.time.LocalDateTime;

import lombok.*;

/**
 * <p>
 * 频道-话题关联表
 * </p>
 *
 * @author zzh
 * @since 2026-05-12
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@TableName("t_channel_topic_rel")
public class ChannelTopicRelDO implements Serializable {

    @TableId(type = IdType.AUTO) // 2. 主键自增策略
    private Long id;

    @TableField("channel_id")
    private Long channelId;

    private Long topicId;

    @TableField(fill = FieldFill.INSERT) // 3. 插入时自动填充创建时间
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE) // 4. 更新时自动填充更新时间
    private LocalDateTime updateTime;
}
