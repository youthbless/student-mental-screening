package com.sms.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sms.config.LlmProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 豆包（火山方舟）实现。调用 OpenAI 兼容的 /chat/completions 端点。
 * 调用失败时回退到兜底模板，不阻断业务流程。
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "llm.provider", havingValue = "doubao")
public class DoubaoLlmServiceImpl implements LlmService {

    /** 最多传给豆包的历史消息条数（不含 system） */
    private static final int MAX_HISTORY_SIZE = 20;

    private final LlmProperties properties;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public DoubaoLlmServiceImpl(LlmProperties properties, RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.properties = properties;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public String empathyReply(Long userId, String userMsg, List<ChatMessage> history) {
        String content = chatWithHistory(
                PromptTemplates.EMPATHY_SYSTEM,
                wrapUserMessage(userMsg),
                wrapHistoricalUserMessages(history));
        if (content == null) {
            return FallbackTemplates.empathyFallback();
        }
        return cleanReply(content);
    }

    /**
     * 调用模型前把学生原文包进 user-message。转义与 {@link PromptTemplates#xml} 相同。
     * 只包将作为 user 发出的内容；助手历史保持原样。危机关键词门在 ChatService，这里不判断。
     */
    private static String wrapUserMessage(String text) {
        return "<user-message>" + PromptTemplates.xml(text) + "</user-message>";
    }

    private static List<ChatMessage> wrapHistoricalUserMessages(List<ChatMessage> history) {
        if (history == null || history.isEmpty()) {
            return history;
        }
        List<ChatMessage> wrapped = new ArrayList<>(history.size());
        for (ChatMessage message : history) {
            if ("ASSISTANT".equalsIgnoreCase(message.getRole())) {
                wrapped.add(message);
            } else {
                wrapped.add(new ChatMessage(message.getRole(), wrapUserMessage(message.getContent())));
            }
        }
        return wrapped;
    }

    @Override
    public AnalysisResult analyze(String scaleType, int totalScore, String answerText) {
        String prompt = PromptTemplates.analyzePrompt(scaleType, totalScore, answerText);
        String content = chatWithHistory("你是一名专业的心理评估辅助助手，只输出要求的 JSON。", prompt, null);
        if (content == null) {
            return FallbackTemplates.analyzeFallback(scaleType, totalScore);
        }
        AnalysisResult r = parseAnalysis(content);
        return r != null ? r : FallbackTemplates.analyzeFallback(scaleType, totalScore);
    }

    @Override
    public KnowledgeReply knowledgeAnswer(String question, List<KnowledgeMaterial> materials) {
        if (materials == null || materials.isEmpty()) {
            return FallbackTemplates.knowledgeFallback(materials);
        }
        String content = chatWithHistory(PromptTemplates.KNOWLEDGE_SYSTEM,
                PromptTemplates.knowledgePrompt(question, materials), null, 0.2);
        if (content == null) {
            return FallbackTemplates.knowledgeFallback(materials);
        }
        KnowledgeReply reply = parseKnowledge(content);
        return reply != null ? reply : FallbackTemplates.knowledgeFallback(materials);
    }

    /**
     * 调用火山方舟 chat/completions，带对话历史；返回 assistant 文本，失败返回 null。
     */
    private String chatWithHistory(String system, String userMsg, List<ChatMessage> history) {
        return chatWithHistory(system, userMsg, history, 0.7);
    }

    private String chatWithHistory(String system, String userMsg, List<ChatMessage> history, double temperature) {
        try {
            LlmProperties.Doubao d = properties.getDoubao();

            // 构造请求体
            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", d.getModel());
            body.put("temperature", temperature);
            // 关闭深度思考：本系统所有调用（共情、量表分析、知识问答）均为固定格式输出，
            // 深度思考实测耗时约 45s，会超出同步链路 30s 超时（前端与 LlmProperties 均为 30s）；关闭后约 7s。
            body.putObject("thinking").put("type", "disabled");

            ArrayNode messages = body.putArray("messages");
            // system
            messages.addObject().put("role", "system").put("content", system);
            // 历史消息（限制条数，避免超长）
            if (history != null && !history.isEmpty()) {
                int fromIndex = Math.max(0, history.size() - MAX_HISTORY_SIZE);
                for (int i = fromIndex; i < history.size(); i++) {
                    ChatMessage m = history.get(i);
                    String role = "ASSISTANT".equalsIgnoreCase(m.getRole()) ? "assistant" : "user";
                    messages.addObject().put("role", role).put("content", m.getContent());
                }
            }
            // 当前用户消息
            messages.addObject().put("role", "user").put("content", userMsg);

            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(d.getApiKey());

            HttpEntity<String> request = new HttpEntity<>(body.toString(), headers);

            ResponseEntity<String> response = restTemplate.postForEntity(d.getEndpoint(), request, String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                log.warn("豆包 API 调用失败，状态码：{}", response.getStatusCode());
                return null;
            }

            JsonNode json = objectMapper.readTree(response.getBody());
            JsonNode choices = json.path("choices");
            if (choices.isMissingNode() || !choices.isArray() || choices.isEmpty()) {
                return null;
            }
            return choices.get(0).path("message").path("content").asText(null);
        } catch (Exception e) {
            log.warn("豆包 API 调用异常，使用兜底内容");
            return null;
        }
    }

    /**
     * 清理豆包回复：去除思考过程、花括号、多余空白，只保留正式回复。
     */
    private String cleanReply(String content) {
        if (content == null) {
            return null;
        }
        // 1. 去除花括号包裹的内容，如 {回复内容}
        content = content.replaceAll("\\{([^}]*)\\}", "$1");
        // 2. 按空行分段，取最后一段非空内容（去除思考过程）
        String[] parts = content.split("\n\n+");
        String result = content;
        for (int i = parts.length - 1; i >= 0; i--) {
            String trimmed = parts[i].trim();
            if (!trimmed.isEmpty()) {
                result = trimmed;
                break;
            }
        }
        return result.trim();
    }

    private AnalysisResult parseAnalysis(String content) {
        try {
            String jsonStr = extractJson(content);
            JsonNode obj = objectMapper.readTree(jsonStr);
            AnalysisResult r = new AnalysisResult();
            r.setSummary(obj.path("summary").asText(null));
            r.setSuggestion(obj.path("suggestion").asText(null));
            if (r.getSummary() == null || r.getSuggestion() == null) {
                return null;
            }
            return r;
        } catch (Exception e) {
            log.warn("解析豆包分析 JSON 失败");
            return null;
        }
    }

    private KnowledgeReply parseKnowledge(String content) {
        try {
            JsonNode obj = objectMapper.readTree(extractJson(content));
            String answer = obj.path("answer").asText(null);
            JsonNode cited = obj.path("citedArticleIds");
            if (answer == null || answer.isBlank() || !cited.isArray()) {
                return null;
            }
            List<Long> ids = new ArrayList<>();
            for (JsonNode id : cited) {
                if (!id.isIntegralNumber()) {
                    return null;
                }
                ids.add(id.asLong());
            }
            return new KnowledgeReply(answer.trim(), ids, false);
        } catch (Exception e) {
            log.warn("解析豆包知识问答 JSON 失败");
            return null;
        }
    }

    /**
     * 去除模型输出的思考过程，只保留正式回复内容。
     * 模型常以 "\n\n" 分隔思考与回复，取最后一段非空内容。
     */
    private String removeThinking(String content) {
        if (content == null) {
            return null;
        }
        String[] parts = content.split("\n\n+");
        for (int i = parts.length - 1; i >= 0; i--) {
            String trimmed = parts[i].trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return content;
    }

    private String extractJson(String content) {
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return content.substring(start, end + 1);
        }
        return content;
    }
}
