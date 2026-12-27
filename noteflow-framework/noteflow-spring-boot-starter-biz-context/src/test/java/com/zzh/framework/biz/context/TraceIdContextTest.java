package com.zzh.framework.biz.context;

import com.zzh.framework.biz.context.context.LoginUserContextHolder;
import com.zzh.framework.biz.context.context.MdcTaskDecorator;
import com.zzh.framework.biz.context.context.TraceIdContextHolder;
import com.zzh.framework.biz.context.filter.HeaderUserId2ContextFilter;
import com.zzh.framework.biz.context.interceptor.FeignRequestInterceptor;
import com.zzh.framework.common.constant.GlobalConstants;
import feign.RequestTemplate;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TraceIdContextTest {

    @AfterEach
    void tearDown() {
        TraceIdContextHolder.clear();
        LoginUserContextHolder.remove();
        MDC.clear();
    }

    @Test
    void filter_shouldPropagateTraceIdAndUserIdAndCleanUpAfterRequest() throws Exception {
        HeaderUserId2ContextFilter filter = new HeaderUserId2ContextFilter();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(GlobalConstants.USER_ID, "10086");
        request.addHeader(GlobalConstants.TRACE_ID_HEADER, "trace-abc-123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        AtomicReference<String> insideTraceId = new AtomicReference<>();
        AtomicReference<String> insideMdc = new AtomicReference<>();
        AtomicReference<Long> insideUserId = new AtomicReference<>();

        FilterChain chain = (req, res) -> {
            insideTraceId.set(TraceIdContextHolder.getTraceId());
            insideMdc.set(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
            insideUserId.set(LoginUserContextHolder.getUserId());
        };

        filter.doFilter(request, response, chain);

        assertEquals("trace-abc-123", insideTraceId.get());
        assertEquals("trace-abc-123", insideMdc.get());
        assertEquals(10086L, insideUserId.get());
        assertEquals("trace-abc-123", response.getHeader(GlobalConstants.TRACE_ID_HEADER));
        // 请求结束后必须彻底清理，防止线程池复用串号
        assertNull(TraceIdContextHolder.getTraceId());
        assertNull(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
        assertNull(LoginUserContextHolder.getUserId());
    }

    @Test
    void feignInterceptor_shouldPropagateUserIdAndTraceIdHeaders() {
        LoginUserContextHolder.setUserId(20001L);
        TraceIdContextHolder.setTraceId("trace-feign-999");

        FeignRequestInterceptor interceptor = new FeignRequestInterceptor();
        RequestTemplate template = new RequestTemplate();
        interceptor.apply(template);

        Collection<String> userHeaders = template.headers().get(GlobalConstants.USER_ID);
        Collection<String> traceHeaders = template.headers().get(GlobalConstants.TRACE_ID_HEADER);
        assertNotNull(userHeaders);
        assertTrue(userHeaders.contains("20001"));
        assertNotNull(traceHeaders);
        assertTrue(traceHeaders.contains("trace-feign-999"));
    }

    @Test
    void mdcTaskDecorator_shouldPropagateContextAcrossThreadsAndRestoreWorkerThread() throws Exception {
        LoginUserContextHolder.setUserId(30001L);
        TraceIdContextHolder.setTraceId("trace-async-777");

        MdcTaskDecorator decorator = new MdcTaskDecorator();
        AtomicReference<String> childTrace = new AtomicReference<>();
        AtomicReference<String> childMdc = new AtomicReference<>();
        AtomicReference<Long> childUser = new AtomicReference<>();

        Runnable decorated = decorator.decorate(() -> {
            childTrace.set(TraceIdContextHolder.getTraceId());
            childMdc.set(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
            childUser.set(LoginUserContextHolder.getUserId());
        });

        // 模拟在无上下文的独立工作线程中执行
        Thread worker = new Thread(() -> {
            TraceIdContextHolder.clear();
            LoginUserContextHolder.remove();
            decorated.run();
            assertNull(TraceIdContextHolder.getTraceId());
            assertNull(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
            assertNull(LoginUserContextHolder.getUserId());
        });
        worker.start();
        worker.join();

        assertEquals("trace-async-777", childTrace.get());
        assertEquals("trace-async-777", childMdc.get());
        assertEquals(30001L, childUser.get());
    }

    @Test
    void runWithTraceId_shouldRestorePreviousTraceIdAfterScope() {
        TraceIdContextHolder.setTraceId("outer-trace");

        AtomicReference<String> inner = new AtomicReference<>();
        TraceIdContextHolder.runWithTraceId("mq-trace-001", () -> {
            inner.set(MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
        });

        assertEquals("mq-trace-001", inner.get());
        assertEquals("outer-trace", TraceIdContextHolder.getTraceId());
        assertEquals("outer-trace", MDC.get(GlobalConstants.TRACE_ID_MDC_KEY));
    }
}
