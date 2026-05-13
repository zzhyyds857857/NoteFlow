package com.zzh.xiaohashu.user.dto.req;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 通过 ID 查询用户请求参数
 * @date 2023/10/23 10:01
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FindUserByIdReqDTO {
    /**
     * 手机号
     */
    @NotNull(message = "用户 ID 不能为空")
    private Long id;
}
