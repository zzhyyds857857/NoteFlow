package com.zzh.xiaohashu.auth.model.dto.verificationcode;

import com.zzh.framework.common.validator.PhoneNumber;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder//创建构造器
public class SendVerificationCodeReqDTO {
    /**
     * 手机号
     */
    @NotBlank(message = "手机号不能为空")//@NotBlank 校验规则 仅字符串 非null、非空、非全空格 message：校验失败提示信息
    @PhoneNumber
    private String phone;
}
