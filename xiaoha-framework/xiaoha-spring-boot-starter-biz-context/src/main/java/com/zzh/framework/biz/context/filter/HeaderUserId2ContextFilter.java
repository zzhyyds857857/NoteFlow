package com.zzh.framework.biz.context.filter;

import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从请求头读取 userId 并设置到 ThreadLocal 上下文
 *
 * 工作流程：
 * 1. 网关鉴权后，将 userId 添加到请求头
 * 2. 微服务通过此过滤器读取请求头中的 userId
 * 3. 设置到 ThreadLocal，供业务逻辑使用
 * 4. 请求结束时清理 ThreadLocal，防止内存泄漏
 *
 * @author zzh
 * @date 2026/05/10
 */
@Slf4j
public class HeaderUserId2ContextFilter extends OncePerRequestFilter {//保证过滤器在每个请求中只被执行一次
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String userId = request.getHeader(GlobalConstants.USER_ID);

        if (StringUtils.isNotBlank(userId)) {
            log.debug("从请求头获取 userId: {}", userId);
            // 设置到 ThreadLocal
            LoginUserContextHolder.setUserId(Long.valueOf(userId));
        } else {
            log.debug("请求头中未找到 userId");
        }

        try {
            chain.doFilter(request, response);
        } finally {
            LoginUserContextHolder.remove();
            log.debug("已清理 ThreadLocal 中的 userId");
        }
    }
}
