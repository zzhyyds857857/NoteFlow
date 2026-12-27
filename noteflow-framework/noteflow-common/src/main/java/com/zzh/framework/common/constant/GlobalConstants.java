package com.zzh.framework.common.constant;

public interface GlobalConstants {
    /**
     * 用户 ID
     */
    String USER_ID = "userId";

    /**
     * 链路追踪 ID 请求头 / MQ 消息头键名
     */
    String TRACE_ID_HEADER = "X-Trace-Id";

    /**
     * 日志 MDC 中的链路追踪 ID 键名
     */
    String TRACE_ID_MDC_KEY = "traceId";
}
