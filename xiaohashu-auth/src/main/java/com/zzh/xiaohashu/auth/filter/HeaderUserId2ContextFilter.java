package com.zzh.xiaohashu.auth.filter;

import cn.dev33.satoken.stp.StpUtil;
import com.zzh.framework.biz.context.LoginUserContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Slf4j
public class HeaderUserId2ContextFilter extends OncePerRequestFilter {//保证过滤器在每个请求中只被执行一次
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // 从 Sa-Token 拿当前登录用户 → 塞进 ThreadLocal
        if (StpUtil.isLogin()) {//验证登录状态
            Long userId = StpUtil.getLoginIdAsLong();//获取 userId
            log.info("===== 设置 userId 到 ThreadLocal，用户 ID: {}", userId);
            LoginUserContextHolder.setUserId(userId);
        }

        try {
            chain.doFilter(request, response);
        } finally {
            // 必须清空 ThreadLocal
            LoginUserContextHolder.remove();
            log.info("===== 移除 ThreadLocal 用户ID");
        }
    }
}
