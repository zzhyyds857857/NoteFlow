package com.zzh.framework.biz.context.filter;

import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从请求头读取 userId 与 X-Trace-Id 并设置到 ThreadLocal / MDC 上下文
 *
 * 工作流程：
 * 1. 网关鉴权后，将 userId、X-Trace-Id 添加到请求头
 * 2. 微服务通过此过滤器读取请求头中的 userId 与 X-Trace-Id（缺失则生成新 TraceId）
 * 3. 设置到 ThreadLocal 与 MDC，供业务逻辑和日志透传使用
 * 4. 请求结束时清理 ThreadLocal 与 MDC，防止内存泄漏与线程复用串号
 *
 * @author zzh
 * @date 2026/05/10
 */
@Slf4j
public class HeaderUserId2ContextFilter extends OncePerRequestFilter {//保证过滤器在每个请求中只被执行一次
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String traceId = request.getHeader(GlobalConstants.TRACE_ID_HEADER);
        if (StringUtils.isBlank(traceId)) {
            traceId = TraceIdContextHolder.generateTraceId();
        }
        TraceIdContextHolder.setTraceId(traceId);
        response.setHeader(GlobalConstants.TRACE_ID_HEADER, traceId);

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
            TraceIdContextHolder.clear();
            log.debug("已清理 ThreadLocal 中的 userId 与 traceId");
        }
    }
}
