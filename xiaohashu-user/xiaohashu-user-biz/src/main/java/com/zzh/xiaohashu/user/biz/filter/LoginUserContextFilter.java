package com.zzh.xiaohashu.user.biz.filter;

import com.zzh.framework.biz.context.LoginUserContextHolder;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(1) // 最先执行，保证在业务方法前拿到 userId
@Slf4j
public class LoginUserContextFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;

        // 1. 从请求头里拿网关传过来的 userId
        String userId= req.getHeader("userId");

        log.info("【过滤器】从请求头获取 userId: {}", userId);

        // 2. 有值就存到上下文
        if (StringUtils.isNotBlank(userId)) {
            LoginUserContextHolder.setUserId(Long.valueOf(userId));
        }

        try {
            // 放行
            chain.doFilter(request, response);
        } finally {
            // 最后清空，防止内存泄漏
            LoginUserContextHolder.remove();
        }
    }
}