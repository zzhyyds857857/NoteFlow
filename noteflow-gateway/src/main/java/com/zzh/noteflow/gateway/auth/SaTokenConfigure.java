package com.zzh.noteflow.gateway.auth;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.reactor.filter.SaReactorFilter;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @Description: [Sa-Token 权限认证] 配置类
 * @Author: zzh
 * @Date: 2022/3/21 10:09
 */
@Configuration
@Slf4j
public class SaTokenConfigure {
    //Sa-Token 鉴权过滤器 在AddUserId2HeaderFilter之后执行
    // 注册 Sa-Token全局过滤器
    @Bean
    public SaReactorFilter getSaReactorFilter() {
        return new SaReactorFilter()
                // 拦截地址
                .addInclude("/**")    // 拦截全部path
                // 鉴权方法：每次访问进入
                .setAuth(obj -> {
                    // 登录校验 -- 拦截所有路由（放行登录/验证码以及游客可浏览的公开只读接口）
                    SaRouter.match("/**")
                            .notMatch("/auth/login") // 排除登录接口用于开放登录
                            .notMatch("/auth/verification/code/send") // 排除验证码发送接口
                            .notMatch("/search/search/note") // 公开只读：发现流与笔记搜索
                            .notMatch("/search/search/user") // 公开只读：用户搜索
                            .notMatch("/note/note/detail") // 公开只读：笔记详情（私密笔记由笔记服务按 userId 校验拦截）
                            .notMatch("/comment/comment/list") // 公开只读：一级评论列表
                            .notMatch("/comment/comment/child/list") // 公开只读：二级子评论列表
                            .notMatch("/actuator/health", "/actuator/info", "/actuator/prometheus") // 放行健康检查与 Prometheus 指标抓取
                            .check(r -> StpUtil.checkLogin()) // 方法校验是否已经登录 拦截未登录请求
                    ;

                    // 权限认证 -- 不同模块, 校验不同权限
                    // 退出登录仅需已登录态，不应绑定业务发帖权限（原误配 app:note:publish 已移除）
                    //SaRouter.match("/auth/user/**", r -> StpUtil.checkPermission("user"));
                    //SaRouter.match("/auth/user/logout", r -> StpUtil.checkRole("admin"));
                    //SaRouter.match("/admin/**", r -> StpUtil.checkPermission("admin"));
                    //SaRouter.match("/goods/**", r -> StpUtil.checkPermission("goods"));
                    //SaRouter.match("/orders/**", r -> StpUtil.checkPermission("orders"));

                    // 更多匹配 ...  //
                })
                .setError(e->{
                    // return SaResult.error(e.getMessage());
                    // 手动抛出异常，抛给全局异常处理器
                    if (e instanceof NotLoginException) { // 未登录异常
                        throw new NotLoginException(e.getMessage(), null, null);
                    } else if (e instanceof NotPermissionException || e instanceof NotRoleException) { // 权限不足，或不具备角色，统一抛出权限不足异常
                        throw new NotPermissionException(e.getMessage());
                    } else { // 其他异常，则抛出一个运行时异常
                        throw new RuntimeException(e.getMessage());
                    }
                })
                ;
    }
}
