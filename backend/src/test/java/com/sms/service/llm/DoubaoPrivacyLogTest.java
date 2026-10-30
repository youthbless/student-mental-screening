package com.sms.service.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sms.config.LlmProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(OutputCaptureExtension.class)
class DoubaoPrivacyLogTest {
    @Test
    void malformedModelOutputAndTransportExceptionsDoNotLogContent(CapturedOutput output) throws Exception {
        String marker = "PRIVATE_TEST_MARKER";
        ObjectMapper mapper = new ObjectMapper();
        RestTemplate rest = mock(RestTemplate.class);
        String body = mapper.writeValueAsString(java.util.Map.of("choices", List.of(
                java.util.Map.of("message", java.util.Map.of("content", marker)))));
        when(rest.postForEntity(anyString(), any(), eq(String.class)))
                .thenReturn(ResponseEntity.ok(body))
                .thenThrow(new IllegalStateException(marker));
        DoubaoLlmServiceImpl service = new DoubaoLlmServiceImpl(new LlmProperties(), rest, mapper);
        var material = new LlmService.KnowledgeMaterial(1L, 1, "标题", "类别", "表现", "评估", "范围");

        assertTrue(service.knowledgeAnswer("问题", List.of(material)).fallback());
        assertTrue(service.knowledgeAnswer("问题", List.of(material)).fallback());
        assertTrue(output.getOut().contains("解析豆包知识问答 JSON 失败"));
        assertTrue(output.getOut().contains("豆包 API 调用异常"));
        assertFalse(output.getAll().contains(marker));
    }
}
