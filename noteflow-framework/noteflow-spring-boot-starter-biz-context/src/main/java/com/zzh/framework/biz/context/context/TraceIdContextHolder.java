package com.zzh.framework.biz.context.context;

import com.alibaba.ttl.TransmittableThreadLocal;
import com.zzh.framework.common.constant.GlobalConstants;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * 全链路 TraceId 上下文管理器（TransmittableThreadLocal + SLF4J MDC 双写）
 * <p>
 * 用于串联 Gateway -> Servlet 微服务 -> Feign RPC -> 异步线程池 -> RocketMQ 消费端的全链路日志。
 */
public final class TraceIdContextHolder {

    private static final TransmittableThreadLocal<String> TRACE_ID_HOLDER = new TransmittableThreadLocal<>();

    private TraceIdContextHolder() {
    }

    /**
     * 生成 32 位无横线 TraceId
     */
    public static String generateTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 设置 TraceId 并同步写入 MDC
     */
    public static void setTraceId(String traceId) {
        if (StringUtils.isBlank(traceId)) {
            clear();
            return;
        }
        TRACE_ID_HOLDER.set(traceId);
        MDC.put(GlobalConstants.TRACE_ID_MDC_KEY, traceId);
    }

    /**
     * 获取当前线程 TraceId（优先取 TTL，兜底取 MDC）
     */
    public static String getTraceId() {
        String traceId = TRACE_ID_HOLDER.get();
        if (StringUtils.isBlank(traceId)) {
            traceId = MDC.get(GlobalConstants.TRACE_ID_MDC_KEY);
        }
        return traceId;
    }

    /**
     * 获取当前 TraceId，若不存在则自动生成并绑定到上下文
     */
    public static String getOrCreateTraceId() {
        String traceId = getTraceId();
        if (StringUtils.isBlank(traceId)) {
            traceId = generateTraceId();
            setTraceId(traceId);
        }
        return traceId;
    }

    /**
     * 清理当前线程 TraceId 与 MDC，防止线程池复用串号
     */
    public static void clear() {
        TRACE_ID_HOLDER.remove();
        MDC.remove(GlobalConstants.TRACE_ID_MDC_KEY);
    }

    /**
     * 在指定 TraceId 作用域内执行任务，结束后自动恢复原上下文（适合 MQ 消费端与定时任务）
     */
    public static void runWithTraceId(String traceId, Runnable action) {
        callWithTraceId(traceId, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 在指定 TraceId 作用域内执行带返回值任务，结束后自动恢复原上下文
     */
    public static <T> T callWithTraceId(String traceId, Supplier<T> supplier) {
        String previous = getTraceId();
        String effective = StringUtils.isNotBlank(traceId) ? traceId : generateTraceId();
        setTraceId(effective);
        try {
            return supplier.get();
        } finally {
            if (StringUtils.isNotBlank(previous)) {
                setTraceId(previous);
            } else {
                clear();
            }
        }
    }
}
