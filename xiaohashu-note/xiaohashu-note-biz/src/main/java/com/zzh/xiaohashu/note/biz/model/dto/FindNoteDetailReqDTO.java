package com.zzh.xiaohashu.note.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 查询笔记详情
 * @date 2022/3/23 11:05
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindNoteDetailReqDTO {
    @NotNull(message = "笔记 ID 不能为空")
    private Long id;
}
