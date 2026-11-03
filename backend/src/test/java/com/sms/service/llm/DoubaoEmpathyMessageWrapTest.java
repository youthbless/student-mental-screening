package com.sms.service.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sms.config.LlmProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DoubaoEmpathyMessageWrapTest {

    /** 与简体相对的繁体字形。提示词正文不得出现这些字。 */
    private static final String TRADITIONAL_ONLY =
            "為與這說們從關醫藥裡後麼還過應絕復條規給議險結評錯務攔鍵詞並溫傾聽達嚴須無內視釋統級簡潔長結構輔導員撥熱線稱療師詢斷論則個對診勵聯係學話體";

    @Test
    void empathyReplyWrapsCurrentAndHistoricalUserTextBeforeTheModel() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        RestTemplate rest = mock(RestTemplate.class);
        when(rest.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(okContent(mapper, "我在听")));
        DoubaoLlmServiceImpl service = new DoubaoLlmServiceImpl(new LlmProperties(), rest, mapper);

        String reply = service.empathyReply(1L, "a <b> & c", List.of(
                new LlmService.ChatMessage("USER", "过去<tag>"),
                new LlmService.ChatMessage("user", "再来>一次"),
                new LlmService.ChatMessage("ASSISTANT", "保持原样 <assistant> & 不转义")));

        assertEquals("我在听", reply);
        JsonNode messages = requestMessages(mapper, rest);
        assertEquals(5, messages.size());

        String system = messages.get(0).path("content").asText();
        assertEquals("system", messages.get(0).path("role").asText());
        assertEquals(PromptTemplates.EMPATHY_SYSTEM, system);
        assertTrue(system.startsWith("你是一名温和、耐心的情绪支持同伴。"));
        assertTrue(system.contains("你不是咨询师、医生或治疗师"));
        assertTrue(system.contains("不得自称或暗示自己是咨询师、医生或治疗师"));
        assertTrue(system.contains("没有任何例外：不给出任何医学建议、用药建议或诊断建议"));
        assertTrue(system.contains("只使用简体中文"));
        assertFalse(system.contains("心理支持陪伴助手"));
        assertFalse(system.contains("咨询师。请"));
        assertEquals(-1, indexOfAny(system, TRADITIONAL_ONLY));

        assertEquals("user", messages.get(1).path("role").asText());
        assertEquals("<user-message>过去&lt;tag&gt;</user-message>", messages.get(1).path("content").asText());
        assertEquals("user", messages.get(2).path("role").asText());
        assertEquals("<user-message>再来&gt;一次</user-message>", messages.get(2).path("content").asText());
        assertEquals("assistant", messages.get(3).path("role").asText());
        assertEquals("保持原样 <assistant> & 不转义", messages.get(3).path("content").asText());
        assertEquals("user", messages.get(4).path("role").asText());
        assertEquals("<user-message>a &lt;b&gt; &amp; c</user-message>", messages.get(4).path("content").asText());
    }

    @Test
    void currentUserMessageIsWrappedAndAmpersandIsEscapedFirst() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        RestTemplate rest = mock(RestTemplate.class);
        when(rest.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(okContent(mapper, "好")));
        DoubaoLlmServiceImpl service = new DoubaoLlmServiceImpl(new LlmProperties(), rest, mapper);

        service.empathyReply(2L, null, null);

        JsonNode messages = requestMessages(mapper, rest);
        assertEquals(2, messages.size());
        assertEquals("<user-message></user-message>", messages.get(1).path("content").asText());

        RestTemplate restWithMarkup = mock(RestTemplate.class);
        when(restWithMarkup.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(okContent(mapper, "好")));
        new DoubaoLlmServiceImpl(new LlmProperties(), restWithMarkup, mapper)
                .empathyReply(2L, "已有&lt;标记&gt;", List.of());
        JsonNode second = requestMessages(mapper, restWithMarkup);
        assertEquals("<user-message>已有&amp;lt;标记&amp;gt;</user-message>",
                second.get(1).path("content").asText());
    }

    @Test
    void analyzeAndKnowledgeAreNotWrappedAsUserMessages() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        RestTemplate rest = mock(RestTemplate.class);
        when(rest.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(okContent(mapper, "{\"summary\":\"s\",\"suggestion\":\"g\"}")));
        DoubaoLlmServiceImpl service = new DoubaoLlmServiceImpl(new LlmProperties(), rest, mapper);

        service.analyze("PHQ9", 1, "第1题 <1> & 分");
        String analyzeBody = requestBody(rest);
        assertFalse(analyzeBody.contains("<user-message>"));
        assertTrue(analyzeBody.contains("<answers>第1题 <1> & 分</answers>"));

        RestTemplate knowledgeRest = mock(RestTemplate.class);
        when(knowledgeRest.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(okContent(mapper,
                        "{\"answer\":\"资料不足\",\"citedArticleIds\":[]}")));
        DoubaoLlmServiceImpl knowledgeService = new DoubaoLlmServiceImpl(new LlmProperties(), knowledgeRest, mapper);
        var material = new LlmService.KnowledgeMaterial(1L, 1, "标<题>", "类&别", "表现", "评估", "范围");
        knowledgeService.knowledgeAnswer("问<题> & 句", List.of(material));
        String knowledgeBody = requestBody(knowledgeRest);
        assertFalse(knowledgeBody.contains("<user-message>"));
        assertTrue(knowledgeBody.contains("<question>问&lt;题&gt; &amp; 句</question>"));
        assertTrue(knowledgeBody.contains("<title>标&lt;题&gt;</title>"));
        assertTrue(knowledgeBody.contains("<category>类&amp;别</category>"));
    }

    private static String okContent(ObjectMapper mapper, String content) throws Exception {
        return mapper.writeValueAsString(java.util.Map.of(
                "choices", List.of(java.util.Map.of("message", java.util.Map.of("content", content)))));
    }

    private static JsonNode requestMessages(ObjectMapper mapper, RestTemplate rest) throws Exception {
        return mapper.readTree(requestBody(rest)).path("messages");
    }

    @SuppressWarnings("unchecked")
    private static String requestBody(RestTemplate rest) {
        ArgumentCaptor<HttpEntity<String>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(rest).postForEntity(anyString(), captor.capture(), eq(String.class));
        return captor.getValue().getBody();
    }

    private static int indexOfAny(String text, String chars) {
        for (int i = 0; i < text.length(); i++) {
            if (chars.indexOf(text.charAt(i)) >= 0) {
                return i;
            }
        }
        return -1;
    }
}
