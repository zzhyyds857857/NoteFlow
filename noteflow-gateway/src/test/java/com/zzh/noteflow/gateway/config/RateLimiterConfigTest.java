package com.zzh.noteflow.gateway.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 网关令牌桶限流维度解析器单元测试
 */
class RateLimiterConfigTest {

    private final RateLimiterConfig config = new RateLimiterConfig();

    @Test
    void resolveKey_shouldPreferUserIdHeaderWhenAuthenticated() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/note/note/like")
                .header("userId", "104")
                .header("X-Forwarded-For", "10.0.0.1")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        assertEquals("user:104", config.resolveKey(exchange));
    }

    @Test
    void resolveKey_shouldFallbackToForwardedIpWhenUnauthenticated() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/auth/login")
                .header("X-Forwarded-For", "203.0.113.9, 10.0.0.2")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        assertEquals("ip:203.0.113.9", config.resolveKey(exchange));
    }

    @Test
    void resolveKey_shouldFallbackToRemoteAddressWhenNoHeaders() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/auth/verification/code/send")
                .remoteAddress(new InetSocketAddress("192.168.1.50", 54321))
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        assertEquals("ip:192.168.1.50", config.resolveKey(exchange));
    }
}
