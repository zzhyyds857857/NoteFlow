package com.zzh.xiaohashu.user.relation.biz.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 查询用户粉丝列表请求参数
 *
 * @author zzh
 * @date 2023/01/05
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindFansListReqDTO {
    @NotNull(message = "查询用户 ID 不能为空")
    private Long userId;

    @NotNull(message = "页码不能为空")
    private Integer pageNo = 1; // 默认值为第一页
}
