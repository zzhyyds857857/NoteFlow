package com.zzh.xiaohashu.note.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 笔记置顶/取消置顶请求参数
 *
 * @author zzh
 * @date 2021/12/28
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TopNoteReqDTO {
    @NotNull(message = "笔记 ID 不能为空")
    private Long id;

    @NotNull(message = "置顶状态不能为空")
    private Boolean isTop;
}
