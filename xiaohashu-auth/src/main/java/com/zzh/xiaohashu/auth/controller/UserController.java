package com.zzh.xiaohashu.auth.controller;

import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.auth.model.dto.user.UserLoginReqDTO;
import com.zzh.xiaohashu.auth.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {
    @Resource
    private UserService userService;//Proxy 代理对象
    @PostMapping("/login")
    @ApiOperationLog(description = "用户登录/注册")
    public Response<String> loginAndRegister(@Validated @RequestBody UserLoginReqDTO userLoginReqDTO) {
        return userService.loginAndRegister(userLoginReqDTO);
    }

    @PostMapping("/logout")
    @ApiOperationLog(description = "用户登出")
    public Response<Void> logout(@RequestHeader("userId") String userId) {
        return userService.logout(Long.valueOf(userId));
    }
}
