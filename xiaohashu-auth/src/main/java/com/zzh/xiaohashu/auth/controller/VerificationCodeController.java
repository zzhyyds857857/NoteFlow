package com.zzh.xiaohashu.auth.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.auth.model.dto.verificationcode.SendVerificationCodeReqDTO;
import com.zzh.xiaohashu.auth.service.VerificationCodeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
public class VerificationCodeController {
    @Resource
    private VerificationCodeService verificationCodeService;

    @PostMapping("/verification/code/send")
    @ApiOperationLog(description = "发送短信验证码")
    public Response<Void> send(@Validated @RequestBody SendVerificationCodeReqDTO sendVerificationCodeReqDTO){//触发自动校验方法入参字段是否合法
        return verificationCodeService.send(sendVerificationCodeReqDTO);
    }

}
