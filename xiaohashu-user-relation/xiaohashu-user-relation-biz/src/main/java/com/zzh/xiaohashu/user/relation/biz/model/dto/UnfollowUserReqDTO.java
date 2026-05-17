package com.zzh.xiaohashu.user.relation.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 取关用户请求参数
 *
 * @author zzh
 * @date 2026/5/15
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UnfollowUserReqDTO {
    @NotNull(message = "被取关用户 ID 不能为空")
    private Long unfollowUserId;
}
