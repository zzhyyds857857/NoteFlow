package com.zzh.framework.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * NumberUtils 零依赖单元测试：验证负数兜底 0、常规数值、万级截断与亿级上限。
 */
class NumberUtilsTest {

    @Test
    void formatNumberString_shouldClampNegativeToZeroAndFormatUnits() {
        assertEquals("0", NumberUtils.formatNumberString(-340));
        assertEquals("0", NumberUtils.formatNumberString(-1));
        assertEquals("0", NumberUtils.formatNumberString(0));
        assertEquals("9999", NumberUtils.formatNumberString(9999));
        assertEquals("1万", NumberUtils.formatNumberString(10000));
        assertEquals("1.2万", NumberUtils.formatNumberString(12345));
        assertEquals("9999万", NumberUtils.formatNumberString(100_000_000L));
    }
}
