package com.zzh.framework.biz.context.interceptor;

import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.Objects;

@Slf4j
public class FeignRequestInterceptor implements RequestInterceptor {
    @Override
    public void apply(RequestTemplate requestTemplate) {
        // 获取当前上下文中的用户 ID
        Long userId = LoginUserContextHolder.getUserId();

        // 若不为空，则添加到请求头中
        if (Objects.nonNull(userId)) {
            requestTemplate.header(GlobalConstants.USER_ID, String.valueOf(userId));
            log.debug("########## feign 请求设置请求头 userId: {}", userId);
        }

        // 透传全链路 TraceId 到下游微服务
        String traceId = TraceIdContextHolder.getTraceId();
        if (StringUtils.isNotBlank(traceId)) {
            requestTemplate.header(GlobalConstants.TRACE_ID_HEADER, traceId);
        }
    }
}
