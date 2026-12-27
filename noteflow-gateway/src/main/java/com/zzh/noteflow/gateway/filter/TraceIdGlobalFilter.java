package com.zzh.noteflow.gateway.filter;

import com.zzh.framework.common.constant.GlobalConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 网关入口全链路 TraceId 过滤器：
 * 优先复用上游传入的 X-Trace-Id，若缺失则生成 32 位新 TraceId，透传给下游服务并回写响应头。
 */
@Component
@Order(-200)
@Slf4j
public class TraceIdGlobalFilter implements GlobalFilter {

    private static final String MDC_TRACE_ID_KEY = "traceId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String traceId = exchange.getRequest().getHeaders().getFirst(GlobalConstants.TRACE_ID_HEADER);
        if (StringUtils.isBlank(traceId)) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        final String finalTraceId = traceId;

        MDC.put(MDC_TRACE_ID_KEY, finalTraceId);
        try {
            log.info("==> Gateway 请求入口: {} {}",
                    exchange.getRequest().getMethod(),
                    exchange.getRequest().getURI().getRawPath());
        } finally {
            MDC.remove(MDC_TRACE_ID_KEY);
        }

        exchange.getResponse().getHeaders().set(GlobalConstants.TRACE_ID_HEADER, finalTraceId);

        ServerWebExchange mutated = exchange.mutate()
                .request(builder -> builder.header(GlobalConstants.TRACE_ID_HEADER, finalTraceId))
                .build();

        return chain.filter(mutated);
    }
}
