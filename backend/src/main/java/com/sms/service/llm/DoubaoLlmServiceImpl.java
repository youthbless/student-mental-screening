package com.sms.service.llm;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.sms.config.LlmProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 豆包（火山方舟）实现。调用 OpenAI 兼容的 /chat/completions 端点。
 * 调用失败时回退到兜底模板，不阻断业务流程。
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "llm.provider", havingValue = "doubao")
public class DoubaoLlmServiceImpl implements LlmService {

    private final LlmProperties properties;

    public DoubaoLlmServiceImpl(LlmProperties properties) {
        this.properties = properties;
    }

    @Override
    public String empathyReply(Long userId, String userMsg) {
        String content = chat(PromptTemplates.EMPATHY_SYSTEM, userMsg);
        if (content == null) {
            return FallbackTemplates.empathyFallback();
        }
        return content.trim();
    }

    @Override
    public AnalysisResult analyze(String scaleType, int totalScore, String answerText) {
        String prompt = PromptTemplates.analyzePrompt(scaleType, totalScore, answerText);
        String content = chat("你是一名专业的心理评估辅助助手，只输出要求的 JSON。", prompt);
        if (content == null) {
            return FallbackTemplates.analyzeFallback(scaleType, totalScore);
        }
        AnalysisResult r = parseAnalysis(content);
        return r != null ? r : FallbackTemplates.analyzeFallback(scaleType, totalScore);
    }

    /**
     * 调用火山方舟 chat/completions，返回 assistant 文本；失败返回 null。
     */
    private String chat(String system, String user) {
        try {
            LlmProperties.Doubao d = properties.getDoubao();
            JSONObject body = new JSONObject();
            body.set("model", d.getModel());
            body.set("temperature", 0.7);

            JSONArray messages = new JSONArray();
            messages.add(new JSONObject().set("role", "system").set("content", system));
            messages.add(new JSONObject().set("role", "user").set("content", user));
            body.set("messages", messages);

            HttpResponse resp = HttpRequest.post(d.getEndpoint())
                    .header("Authorization", "Bearer " + d.getApiKey())
                    .header("Content-Type", "application/json")
                    .body(body.toString())
                    .timeout(d.getTimeoutMs())
                    .execute();

            if (!resp.isOk()) {
                log.warn("豆包 API 调用失败，状态码：{}，响应：{}", resp.getStatus(), resp.body());
                return null;
            }
            JSONObject json = JSONUtil.parseObj(resp.body());
            JSONArray choices = json.getJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                return null;
            }
            return choices.getJSONObject(0).getJSONObject("message").getStr("content");
        } catch (Exception e) {
            log.warn("豆包 API 调用异常：{}", e.getMessage());
            return null;
        }
    }

    private AnalysisResult parseAnalysis(String content) {
        try {
            String jsonStr = extractJson(content);
            JSONObject obj = JSONUtil.parseObj(jsonStr);
            AnalysisResult r = new AnalysisResult();
            r.setSummary(obj.getStr("summary"));
            r.setSuggestion(obj.getStr("suggestion"));
            if (r.getSummary() == null || r.getSuggestion() == null) {
                return null;
            }
            return r;
        } catch (Exception e) {
            log.warn("解析豆包分析 JSON 失败：{}", e.getMessage());
            return null;
        }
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
