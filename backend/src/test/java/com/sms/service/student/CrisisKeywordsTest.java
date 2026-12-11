package com.sms.service.student;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 危机关键词的变形写法仍要命中，避免固定安全提示被绕过。 */
class CrisisKeywordsTest {

    @Test
    void zeroWidthAndFullWidthVariantsStillMatch() {
        assertTrue(CrisisKeywords.matches("自杀"));
        assertTrue(CrisisKeywords.matches("自\u200B杀"));
        assertTrue(CrisisKeywords.matches("自\uFEFF杀"));
        assertTrue(CrisisKeywords.matches("ＳＵＩＣＩＤＥ"));
        assertTrue(CrisisKeywords.matches("self-harm"));
        assertTrue(CrisisKeywords.matches("kill myself"));
        assertTrue(CrisisKeywords.matches("我不想活了"));
    }

    @Test
    void addedTermsCoverCommonExpressions() {
        assertTrue(CrisisKeywords.matches("我最近总是想自伤"));
        assertTrue(CrisisKeywords.matches("想吞药"));
        assertTrue(CrisisKeywords.matches("suicidal thoughts"));
        assertTrue(CrisisKeywords.matches("overdose"));
    }

    @Test
    void ordinaryTextDoesNotMatch() {
        assertFalse(CrisisKeywords.matches(null));
        assertFalse(CrisisKeywords.matches("   "));
        assertFalse(CrisisKeywords.matches("今天作业很多，有点累"));
        assertFalse(CrisisKeywords.matches("考试让我紧张"));
    }
}
