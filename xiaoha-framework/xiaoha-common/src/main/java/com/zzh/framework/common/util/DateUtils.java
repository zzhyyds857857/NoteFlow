package com.zzh.framework.common.util;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

public class DateUtils {
    /**
     * LocalDateTime 转时间戳
     *
     * @param localDateTime
     * @return
     */
    public static Long localDateTime2Timestamp(LocalDateTime localDateTime) {
        return localDateTime.toInstant(ZoneOffset.UTC).toEpochMilli();
        // 将这个本地时间按照 UTC时区（世界协调时间）来解释，并转换为 Instant 对象 是Java中表示时间戳的类，代表时间轴上的一个瞬时点
        //将 Instant 对象转换为自Unix纪元（1970-01-01T00:00:00Z）以来的毫秒数
    }
}
