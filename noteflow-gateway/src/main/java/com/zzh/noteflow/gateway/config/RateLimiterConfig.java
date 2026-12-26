package com.zzh.noteflow.gateway.config;

import org.apache.commons.lang3.StringUtils;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.Objects;

/**
 * 网关令牌桶限流 KeyResolver 配置
 * <p>
 * 配合 Spring Cloud Gateway 内置 RequestRateLimiter（基于 Redis + Lua 令牌桶算法）：
 * 已登录请求优先按 userId 维度限流；未登录请求（如登录、验证码发送）按客户端 IP 限流。
 */
@Configuration
public class RateLimiterConfig {

    private static final String HEADER_USER_ID = "userId";
    private static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";

    @Bean("userOrIpKeyResolver")
    public KeyResolver userOrIpKeyResolver() {
        return exchange -> Mono.just(resolveKey(exchange));
    }

    /**
     * 解析限流维度 Key（包级可见，便于单元测试）
     */
    String resolveKey(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest();

        // 1. 优先取 AddUserId2HeaderFilter 透传的登录用户 ID
        String userId = request.getHeaders().getFirst(HEADER_USER_ID);
        if (StringUtils.isNotBlank(userId)) {
            return "user:" + userId.trim();
        }

        // 2. 未登录场景回退到代理透传 IP（X-Forwarded-For 第一跳）
        String forwardedFor = request.getHeaders().getFirst(HEADER_X_FORWARDED_FOR);
        if (StringUtils.isNotBlank(forwardedFor)) {
            String firstIp = forwardedFor.split(",")[0].trim();
            if (StringUtils.isNotBlank(firstIp)) {
                return "ip:" + firstIp;
            }
        }

        // 3. 直连场景取远端地址
        InetSocketAddress remoteAddress = request.getRemoteAddress();
        if (Objects.nonNull(remoteAddress) && Objects.nonNull(remoteAddress.getAddress())) {
            return "ip:" + remoteAddress.getAddress().getHostAddress();
        }
        return "ip:unknown";
    }
}
