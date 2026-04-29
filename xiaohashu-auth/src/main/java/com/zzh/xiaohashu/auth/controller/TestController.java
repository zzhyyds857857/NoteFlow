package com.zzh.xiaohashu.auth.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.zzh.framework.biz.operationlog.aspect.ApiOperationLog;
import com.zzh.framework.common.response.Response;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;


@RestController
public class TestController {
    @GetMapping("/test")
    @ApiOperationLog(description = "测试接口")
    public Response test(){
        return Response.success("hello");
    }

    @PostMapping("/test2")
    @ApiOperationLog(description = "测试接口2")
    public Response<User> test2(@RequestBody @Validated User user) {//触发自动校验方法入参字段是否合法
        //int i = 1 / 0;
        return Response.success(user);
    }

    // 测试登录，浏览器访问： http://localhost:8081/user/doLogin?username=zhang&password=123456
    @RequestMapping("/user/doLogin")
    public String doLogin(String username, String password){
        if("zhang".equals(username)&&"123456".equals(password)){
            StpUtil.login(10001);
            return "登录成功";
        }
        return "登录失败";
    }

    // 查询登录状态，浏览器访问： http://localhost:8081/user/isLogin
    @RequestMapping("/user/isLogin")
    public String isLogin(){
        return "isLogin="+StpUtil.isLogin();
    }

}
