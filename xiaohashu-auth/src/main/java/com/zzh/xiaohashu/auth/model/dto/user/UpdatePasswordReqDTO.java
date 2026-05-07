package com.zzh.xiaohashu.auth.model.dto.user;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author zzh
 * @description 更新密码请求参数
 * @date 2023/10/23 14:08
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class UpdatePasswordReqDTO {

    @NotBlank(message = "新密码不能为空")
    private String newPassword;
}
