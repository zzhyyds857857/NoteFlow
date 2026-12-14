package com.zzh.noteflow.auth.service;

import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.auth.model.dto.verificationcode.SendVerificationCodeReqDTO;

public interface VerificationCodeService {
    /**
     * 发送短信验证码
     * @param sendVerificationCodeReqDTO
     * @return
     */
    Response<Void> send(SendVerificationCodeReqDTO sendVerificationCodeReqDTO);
}
