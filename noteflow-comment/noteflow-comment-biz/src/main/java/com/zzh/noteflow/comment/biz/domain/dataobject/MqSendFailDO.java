package com.zzh.noteflow.comment.biz.domain.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * MQ 发送失败记录表
 * </p>
 *
 * @author zzh
 * @since 2026-05-31
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("t_mq_send_fail")
public class MqSendFailDO implements Serializable {

    /**
     * 状态常量：0-待重试，2-超过最大重试次数（死信/待人工介入）
     */
    public static final int STATUS_PENDING = 0;
    public static final int STATUS_DEAD_LETTER = 2;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * MQ 主题
     */
    private String topic;

    /**
     * 消息体 JSON
     */
    private String bodyJson;

    /**
     * 已重试次数
     */
    private Integer retryCount;

    /**
     * 重试状态：0-待重试，2-超过最大重试次数（待人工介入）
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
