package com.sms.service.llm;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Mock 实现：未接入豆包时用于联调，返回确定性的兜底内容。
 */
@Service
@ConditionalOnProperty(name = "llm.provider", havingValue = "mock", matchIfMissing = true)
public class MockLlmServiceImpl implements LlmService {

    @Override
    public String empathyReply(Long userId, String userMsg, List<ChatMessage> history) {
        return FallbackTemplates.empathyFallback();
    }

    @Override
    public AnalysisResult analyze(String scaleType, int totalScore, String answerText) {
        return FallbackTemplates.analyzeFallback(scaleType, totalScore);
    }

    @Override
    public KnowledgeReply knowledgeAnswer(String question, List<KnowledgeMaterial> materials) {
        return FallbackTemplates.knowledgeFallback(materials);
    }
}
