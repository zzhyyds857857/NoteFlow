package com.zzh.xiaohashu.note.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 收藏笔记请求参数
 * @date 2022/1/27 11:05
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CollectNoteReqDTO {
    @NotNull(message = "笔记 ID 不能为空")
    private Long id;
}
