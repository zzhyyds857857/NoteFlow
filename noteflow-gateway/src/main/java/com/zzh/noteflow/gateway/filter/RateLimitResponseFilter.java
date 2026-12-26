package com.zzh.noteflow.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zzh.framework.common.response.Response;
import com.zzh.noteflow.gateway.enums.ResponseCodeEnum;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关限流统一响应过滤器
 * <p>
 * Spring Cloud Gateway 内置 RequestRateLimiter 触发限流时默认直接返回 HTTP 429 且无响应体，
 * 本过滤器在响应完成前拦截 429 空响应，将其统一包装为平台标准的 Response JSON 格式。
 */
@Slf4j
@Component
@Order(-50)
public class RateLimitResponseFilter implements GlobalFilter {

    @Resource
    private ObjectMapper objectMapper;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse originalResponse = exchange.getResponse();

        ServerHttpResponseDecorator decoratedResponse = new ServerHttpResponseDecorator(originalResponse) {
            @Override
            public Mono<Void> setComplete() {
                if (getStatusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                    return writeRateLimitJson(originalResponse, exchange);
                }
                return super.setComplete();
            }
        };

        return chain.filter(exchange.mutate().response(decoratedResponse).build());
    }

    private Mono<Void> writeRateLimitJson(ServerHttpResponse response, ServerWebExchange exchange) {
        log.warn("==> 触发网关令牌桶限流, path: {}", exchange.getRequest().getURI().getPath());
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        Response<?> result = Response.fail(ResponseCodeEnum.TOO_MANY_REQUESTS);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(result);
            DataBuffer buffer = response.bufferFactory().wrap(bytes);
            return response.writeWith(Mono.just(buffer));
        } catch (Exception e) {
            log.error("==> 序列化限流响应 JSON 异常", e);
            return response.setComplete();
        }
    }
}
