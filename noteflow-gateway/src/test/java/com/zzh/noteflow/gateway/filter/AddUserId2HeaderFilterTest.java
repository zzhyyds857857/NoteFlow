package com.zzh.noteflow.gateway.filter;

import cn.dev33.satoken.exception.SaTokenContextException;
import cn.dev33.satoken.reactor.context.SaReactorSyncHolder;
import com.zzh.framework.common.constant.GlobalConstants;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class AddUserId2HeaderFilterTest {

    private AddUserId2HeaderFilter filterWithUser(Long userId) {
        return new AddUserId2HeaderFilter() {
            @Override
            Long resolveLoginUserId() {
                return userId;
            }
        };
    }

    @Test
    void filter_whenUnauthenticatedWithSpoofedUserIdHeader_shouldStripAllVariants() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/note/note/detail")
                        .header("userId", "99999")
                        .header("UserId", "88888")
        );
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filterWithUser(null).filter(exchange, chain).block();

        assertNull(captured.get().getRequest().getHeaders().getFirst(GlobalConstants.USER_ID));
        assertNull(captured.get().getRequest().getHeaders().get(GlobalConstants.USER_ID));
        assertThrows(SaTokenContextException.class, SaReactorSyncHolder::getExchange);
    }

    @Test
    void filter_whenAuthenticatedWithSpoofedUserIdHeader_shouldOverwriteNotAppend() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/note/note/delete")
                        .header(GlobalConstants.USER_ID, "99999")
        );
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filterWithUser(1001L).filter(exchange, chain).block();

        List<String> values = captured.get().getRequest().getHeaders().get(GlobalConstants.USER_ID);
        assertEquals(List.of("1001"), values);
        assertEquals("1001", captured.get().getRequest().getHeaders().getFirst(GlobalConstants.USER_ID));
        assertThrows(SaTokenContextException.class, SaReactorSyncHolder::getExchange);
    }

    @Test
    void filter_whenAuthenticatedWithoutIncomingHeader_shouldInjectTrustedUserId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/note/note/publish")
        );
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filterWithUser(2002L).filter(exchange, chain).block();

        assertEquals(List.of("2002"), captured.get().getRequest().getHeaders().get(GlobalConstants.USER_ID));
        assertThrows(SaTokenContextException.class, SaReactorSyncHolder::getExchange);
    }

    @Test
    void filter_whenAuthLookupThrowsWithSpoofedHeader_shouldStillStripUserIdAndClearContext() {
        AddUserId2HeaderFilter throwingFilter = new AddUserId2HeaderFilter() {
            @Override
            Long resolveLoginUserId() {
                throw new RuntimeException("Redis unreachable");
            }
        };
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/note/note/detail")
                        .header(GlobalConstants.USER_ID, "99999")
        );
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        throwingFilter.filter(exchange, chain).block();

        assertNull(captured.get().getRequest().getHeaders().getFirst(GlobalConstants.USER_ID));
        assertThrows(SaTokenContextException.class, SaReactorSyncHolder::getExchange);
    }
}
