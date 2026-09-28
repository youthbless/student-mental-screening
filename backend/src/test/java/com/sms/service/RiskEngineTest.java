package com.sms.service;

import com.sms.common.enums.RiskLevel;
import com.sms.common.enums.ScaleType;
import com.sms.config.RiskThreshold;
import com.sms.mapper.ConfigItemMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RiskEngine 单元测试 — 覆盖所有风险分级规则和边界条件。
 */
@ExtendWith(MockitoExtension.class)
class RiskEngineTest {

    private RiskEngine riskEngine;

    @BeforeEach
    void setUp() {
        RiskThreshold threshold = new RiskThreshold(null);
        // 默认阈值: yellow=10, red=15, crisisQ9=2
        riskEngine = new RiskEngine(threshold);
    }

    @Test
    @DisplayName("PHQ-9 总分 9 分应为 GREEN")
    void phq9_score9_shouldBeGreen() {
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 9, Collections.nCopies(9, 0));
        assertEquals(RiskLevel.GREEN, level);
    }

    @Test
    @DisplayName("PHQ-9 总分 10 分应为 YELLOW（边界值）")
    void phq9_score10_shouldBeYellow() {
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 10, Collections.nCopies(9, 1));
        assertEquals(RiskLevel.YELLOW, level);
    }

    @Test
    @DisplayName("PHQ-9 总分 14 分应为 YELLOW（边界值）")
    void phq9_score14_shouldBeYellow() {
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 14,
                Arrays.asList(2, 2, 2, 2, 2, 2, 1, 1, 0));
        assertEquals(RiskLevel.YELLOW, level);
    }

    @Test
    @DisplayName("PHQ-9 总分 15 分应为 RED（边界值）")
    void phq9_score15_shouldBeRed() {
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 15,
                Arrays.asList(2, 2, 2, 2, 2, 2, 1, 1, 1));
        assertEquals(RiskLevel.RED, level);
    }

    @Test
    @DisplayName("GAD-7 总分 9 分应为 GREEN")
    void gad7_score9_shouldBeGreen() {
        RiskLevel level = riskEngine.evaluate(ScaleType.GAD7, 9, Collections.nCopies(7, 1));
        assertEquals(RiskLevel.GREEN, level);
    }

    @Test
    @DisplayName("GAD-7 总分 10 分应为 YELLOW")
    void gad7_score10_shouldBeYellow() {
        RiskLevel level = riskEngine.evaluate(ScaleType.GAD7, 10, Collections.nCopies(7, 1));
        assertEquals(RiskLevel.YELLOW, level);
    }

    @Test
    @DisplayName("GAD-7 总分 15 分应为 RED")
    void gad7_score15_shouldBeRed() {
        RiskLevel level = riskEngine.evaluate(ScaleType.GAD7, 15, Collections.nCopies(7, 2));
        assertEquals(RiskLevel.RED, level);
    }

    @Test
    @DisplayName("PHQ-9 第 9 题得分 2 分（危机项）直接判 RED")
    void phq9_crisisQ9_score2_shouldBeRed() {
        // 总分仅 5 分（GREEN 范围），但第 9 题 2 分
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 5,
                Arrays.asList(1, 1, 0, 0, 1, 0, 0, 0, 2));
        assertEquals(RiskLevel.RED, level);
    }

    @Test
    @DisplayName("PHQ-9 第 9 题得分 3 分（危机项）直接判 RED")
    void phq9_crisisQ9_score3_shouldBeRed() {
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 3,
                Arrays.asList(0, 0, 0, 0, 0, 0, 0, 0, 3));
        assertEquals(RiskLevel.RED, level);
    }

    @Test
    @DisplayName("PHQ-9 第 9 题得分 1 分不触发危机")
    void phq9_crisisQ9_score1_shouldNotTriggerCrisis() {
        RiskLevel level = riskEngine.evaluate(ScaleType.PHQ9, 5,
                Arrays.asList(1, 1, 0, 0, 1, 0, 0, 0, 1));
        assertEquals(RiskLevel.GREEN, level);
    }

    @Test
    @DisplayName("GAD-7 无危机项判定（第 9 题不适用于 GAD-7）")
    void gad7_noCrisisItem() {
        // GAD-7 只有 7 题，第 9 题不存在
        RiskLevel level = riskEngine.evaluate(ScaleType.GAD7, 15, Collections.nCopies(7, 2));
        assertEquals(RiskLevel.RED, level);
    }

    @Test
    @DisplayName("危机原因描述正确")
    void crisisReason_shouldDescribeCorrectly() {
        String reason = riskEngine.crisisReason(ScaleType.PHQ9,
                Arrays.asList(0, 0, 0, 0, 0, 0, 0, 0, 2));
        assertNotNull(reason);
        assertTrue(reason.contains("第 9 题"));
        assertTrue(reason.contains("2"));
    }

    @Test
    @DisplayName("无危机时返回 null")
    void crisisReason_noCrisis_shouldReturnNull() {
        String reason = riskEngine.crisisReason(ScaleType.PHQ9,
                Arrays.asList(1, 1, 0, 0, 1, 0, 0, 0, 0));
        assertNull(reason);
    }
}
