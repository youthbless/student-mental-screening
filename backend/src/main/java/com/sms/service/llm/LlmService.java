package com.sms.service.llm;

import java.util.List;

/**
 * 大模型服务抽象。核心原则：AI 仅交互、不判风险。
 * 通过 application.yml 的 llm.provider 切换 mock / doubao 两种实现。
 */
public interface LlmService {

    /**
     * 共情回复
     *
     * @param userId     用户 ID
     * @param userMsg    学生当前输入
     * @param history    对话历史列表（旧到新），每条包含 role 与 content
     */
    String empathyReply(Long userId, String userMsg, List<ChatMessage> history);

    /**
     * 生成量表分析的摘要与建议（结构化）
     *
     * @param scaleType  量表类型
     * @param totalScore 总分
     * @param answerText 已组织好的题目与得分文本（用于提示词）
     */
    AnalysisResult analyze(String scaleType, int totalScore, String answerText);

    /**
     * 基于已审核知识条目生成解释。实现必须只使用传入条目，并返回本次条目中的 ID。
     *
     * @param question  学生问题
     * @param materials 本次检索到的已审核条目
     */
    KnowledgeReply knowledgeAnswer(String question, List<KnowledgeMaterial> materials);

    /**
     * 对话消息（用于传递历史）
     */
    class ChatMessage {
        private String role;
        private String content;

        public ChatMessage() {}

        public ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }

    record KnowledgeMaterial(Long articleId, Integer version, String title, String category,
                             String manifestations, String assessmentGuide, String applicability) {
    }

    /**
     * @param fallback 为 true 表示未使用模型生成，answer 是已审核条目原文
     */
    record KnowledgeReply(String answer, List<Long> citedArticleIds, boolean fallback) {
    }
}
