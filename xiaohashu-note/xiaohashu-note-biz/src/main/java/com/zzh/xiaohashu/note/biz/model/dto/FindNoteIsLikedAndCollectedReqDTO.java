package com.zzh.xiaohashu.note.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 查询笔记是否被点赞和收藏的请求参数
 * @date 2023/3/5 17:05
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindNoteIsLikedAndCollectedReqDTO {

    @NotNull(message = "笔记 ID 不能为空")
    private Long noteId;
}
