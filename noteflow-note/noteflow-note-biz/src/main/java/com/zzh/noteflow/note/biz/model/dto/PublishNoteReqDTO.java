package com.zzh.noteflow.note.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @author zzh
 * @description 发布笔记请求参数
 * @date 2022/3/23 11:01
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class PublishNoteReqDTO {

    @NotNull(message = "笔记类型不能为空")
    private Integer type;

    private List<String> imgUris;

    private String videoUri;

    private String title;

    private String content;

    private Long topicId;

    /**
     * 可见范围（可选）：0 公开可见（默认），1 仅自己可见
     */
    private Integer visible;
}
