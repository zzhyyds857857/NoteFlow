package com.zzh.noteflow.gateway.filter;

import com.zzh.framework.common.constant.GlobalConstants;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TraceIdGlobalFilterTest {

    private final TraceIdGlobalFilter filter = new TraceIdGlobalFilter();

    @Test
    void filter_whenNoHeader_shouldGenerateTraceIdForDownstreamAndResponse() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/note/note/detail"));
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        String downstreamHeader = captured.get().getRequest().getHeaders().getFirst(GlobalConstants.TRACE_ID_HEADER);
        String responseHeader = exchange.getResponse().getHeaders().getFirst(GlobalConstants.TRACE_ID_HEADER);
        assertNotNull(downstreamHeader);
        assertEquals(32, downstreamHeader.length());
        assertEquals(downstreamHeader, responseHeader);
    }

    @Test
    void filter_whenHeaderProvided_shouldReuseExistingTraceId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/note/note/detail")
                        .header(GlobalConstants.TRACE_ID_HEADER, "client-trace-001")
        );
        AtomicReference<ServerWebExchange> captured = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            captured.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals("client-trace-001", captured.get().getRequest().getHeaders().getFirst(GlobalConstants.TRACE_ID_HEADER));
        assertEquals("client-trace-001", exchange.getResponse().getHeaders().getFirst(GlobalConstants.TRACE_ID_HEADER));
    }
}
