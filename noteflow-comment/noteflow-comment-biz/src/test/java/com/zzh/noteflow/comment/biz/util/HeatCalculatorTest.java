package com.zzh.noteflow.comment.biz.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * HeatCalculator 评论热度计算单元测试
 */
class HeatCalculatorTest {

    @Test
    void calculateHeat_shouldApplyWeightsAndRoundHalfUp() {
        assertEquals(new BigDecimal("0.00"), HeatCalculator.calculateHeat(0, 0));
        // 10 * 0.7 + 5 * 0.3 = 8.50
        assertEquals(new BigDecimal("8.50"), HeatCalculator.calculateHeat(10, 5));
        // 1 * 0.7 + 1 * 0.3 = 1.00
        assertEquals(new BigDecimal("1.00"), HeatCalculator.calculateHeat(1, 1));
        // 大数值无溢出
        assertEquals(new BigDecimal("100000.00"), HeatCalculator.calculateHeat(100000, 100000));
    }
}
