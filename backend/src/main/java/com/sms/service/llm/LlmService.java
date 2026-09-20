package com.sms.service.llm;

/**
 * 大模型服务抽象。核心原则：AI 仅交互、不判风险。
 * 通过 application.yml 的 llm.provider 切换 mock / doubao 两种实现。
 */
public interface LlmService {

    /**
     * 共情回复
     *
     * @param userId  用户 ID（便于将来加载对话上下文）
     * @param userMsg 学生输入
     */
    String empathyReply(Long userId, String userMsg);

    /**
     * 生成量表分析的摘要与建议（结构化）
     *
     * @param scaleType  量表类型
     * @param totalScore 总分
     * @param answerText 已组织好的题目与得分文本（用于提示词）
     */
    AnalysisResult analyze(String scaleType, int totalScore, String answerText);
}
