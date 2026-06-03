package com.zzh.xiaohashu.comment.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 点赞评论请求参数
 * @date 2023/3/23 16:05
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LikeCommentReqDTO {

    @NotNull(message = "评论 ID 不能为空")
    private Long commentId;

}
