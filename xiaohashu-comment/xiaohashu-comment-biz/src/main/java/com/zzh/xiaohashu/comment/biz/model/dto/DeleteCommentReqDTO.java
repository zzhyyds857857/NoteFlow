package com.zzh.xiaohashu.comment.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 删除评论请求参数
 * @date 2021/3/1
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DeleteCommentReqDTO {

    @NotNull(message = "评论 ID 不能为空")
    private Long commentId;
}
