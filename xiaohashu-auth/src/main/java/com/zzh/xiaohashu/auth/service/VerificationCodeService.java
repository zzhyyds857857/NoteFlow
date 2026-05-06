package com.zzh.xiaohashu.auth.service;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.auth.model.dto.verificationcode.SendVerificationCodeReqDTO;

public interface VerificationCodeService {
    /**
     * 发送短信验证码
     * @param sendVerificationCodeReqDTO
     * @return
     */
    Response<Void> send(SendVerificationCodeReqDTO sendVerificationCodeReqDTO);
}
