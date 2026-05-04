package com.zzh.xiaohashu.auth.controller;

import com.zzh.framework.common.response.Response;
import com.zzh.xiaohashu.auth.model.dto.user.UserLoginReqDTO;
import com.zzh.xiaohashu.auth.service.UserService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {
    @Resource
    private UserService userService;//Proxy 代理对象
    @PostMapping("/login")
    public Response<String> loginAndRegister(@Validated @RequestBody UserLoginReqDTO userLoginReqDTO) {
        return userService.loginAndRegister(userLoginReqDTO);
    }
}
