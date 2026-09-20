package com.sms.service.llm;

import lombok.Data;

/**
 * AI 分析结果（仅摘要与建议，不含风险等级——风险由风险引擎计算）
 */
@Data
public class AnalysisResult {

    private String summary;

    private String suggestion;
}
