package com.zzh.framework.biz.context.context;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

/**
 * 异步线程池上下文装饰器：将提交线程的 MDC、TraceId 与 LoginUserContextHolder 透传至子线程，并在任务结束后清理。
 */
public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> contextMap = MDC.getCopyOfContextMap();
        String traceId = TraceIdContextHolder.getTraceId();
        Long userId = LoginUserContextHolder.getUserId();

        return () -> {
            Map<String, String> previousMdc = MDC.getCopyOfContextMap();
            String previousTraceId = TraceIdContextHolder.getTraceId();
            Long previousUserId = LoginUserContextHolder.getUserId();
            try {
                if (contextMap != null) {
                    MDC.setContextMap(contextMap);
                } else {
                    MDC.clear();
                }
                if (traceId != null) {
                    TraceIdContextHolder.setTraceId(traceId);
                }
                if (userId != null) {
                    LoginUserContextHolder.setUserId(userId);
                } else {
                    LoginUserContextHolder.remove();
                }
                runnable.run();
            } finally {
                if (previousMdc != null) {
                    MDC.setContextMap(previousMdc);
                } else {
                    MDC.clear();
                }
                if (previousTraceId != null) {
                    TraceIdContextHolder.setTraceId(previousTraceId);
                } else {
                    TraceIdContextHolder.clear();
                }
                if (previousUserId != null) {
                    LoginUserContextHolder.setUserId(previousUserId);
                } else {
                    LoginUserContextHolder.remove();
                }
            }
        };
    }
}
