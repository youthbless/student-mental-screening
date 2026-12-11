package com.sms.service.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sms.config.LlmProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 模型输出缺内容时必须回退兜底文案，回复本身不得被截断。 */
class DoubaoReplyGuardTest {

    private static DoubaoLlmServiceImpl service(RestTemplate rest, ObjectMapper mapper) {
        return new DoubaoLlmServiceImpl(new LlmProperties(), rest, mapper);
    }

    private static String content(ObjectMapper mapper, String text) throws Exception {
        return mapper.writeValueAsString(Map.of(
                "choices", List.of(Map.of("message", Map.of("content", text)))));
    }

    @Test
    void blankOrNonTextualSummaryFallsBackInsteadOfOverwritingWithEmptyText() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        for (String body : List.of(
                "{\"summary\":\"\",\"suggestion\":\"建议\"}",
                "{\"summary\":{},\"suggestion\":\"建议\"}",
                "{\"summary\":null,\"suggestion\":\"建议\"}",
                "{\"suggestion\":\"建议\"}")) {
            RestTemplate rest = mock(RestTemplate.class);
            when(rest.postForEntity(anyString(), any(), eq(String.class)))
                    .thenReturn(ResponseEntity.ok(content(mapper, body)));
            AnalysisResult result = service(rest, mapper).analyze("PHQ9", 5, "作答");
            AnalysisResult fallback = FallbackTemplates.analyzeFallback("PHQ9", 5);
            assertEquals(fallback.getSummary(), result.getSummary(), body);
            assertEquals(fallback.getSuggestion(), result.getSuggestion(), body);
        }
    }

    @Test
    void blankEmpathyReplyUsesFallback() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        RestTemplate rest = mock(RestTemplate.class);
        for (String text : List.of("   ", "{ }", "\u3000")) {
            when(rest.postForEntity(anyString(), any(), eq(String.class)))
                    .thenReturn(ResponseEntity.ok(content(mapper, text)));
            assertEquals(FallbackTemplates.empathyFallback(), service(rest, mapper).empathyReply(1L, "你好", List.of()));
        }
    }

    @Test
    void empathyReplyKeepsEveryParagraphAndOnlyUnwrapsOuterBraces() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        RestTemplate rest = mock(RestTemplate.class);
        when(rest.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(content(mapper, "我在这里听你说。\n\n如果情况紧急，请拨打 12356。")));
        assertEquals("我在这里听你说。\n\n如果情况紧急，请拨打 12356。",
                service(rest, mapper).empathyReply(1L, "我很难受", List.of()));

        RestTemplate wrapped = mock(RestTemplate.class);
        when(wrapped.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(content(mapper, "{回复内容}")));
        assertEquals("回复内容", service(wrapped, mapper).empathyReply(1L, "我很难受", List.of()));
    }
}
