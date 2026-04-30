package com.zzh.xiaohashu.auth.model.dto.verificationcode;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SendVerificationCodeReqDTO {
    /**
     * 手机号
     */
    @NotBlank(message = "手机号不能为空")
    private String phone;
}
