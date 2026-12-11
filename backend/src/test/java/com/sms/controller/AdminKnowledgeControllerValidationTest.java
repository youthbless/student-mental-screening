package com.sms.controller;

import com.sms.common.GlobalExceptionHandler;
import com.sms.service.admin.AdminKnowledgeService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.LocalDate;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AdminKnowledgeControllerValidationTest {
    @Test
    void invalidContentAndReviewAreRejectedAtHttpBoundary() throws Exception {
        var service = mock(AdminKnowledgeService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new AdminKnowledgeController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        for (String body : new String[]{
                "{\"title\":\"标题\",\"category\":\" \",\"manifestations\":\"表现\",\"assessmentGuide\":\"说明\",\"applicability\":\"范围\",\"sourceName\":\"来源\",\"sourceUrl\":\"https://example.org\"}",
                "{\"title\":\"标题\",\"category\":\"类别\",\"manifestations\":\"" + "字".repeat(5001) + "\",\"assessmentGuide\":\"说明\",\"applicability\":\"范围\",\"sourceName\":\"来源\",\"sourceUrl\":\"https://example.org\"}"}) {
            mvc.perform(post("/api/admin/knowledge").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(jsonPath("$.code").value(400));
        }
        String future = "{\"expectedRevision\":1,\"reviewerName\":\"审核人\",\"reviewEvidence\":\"依据\",\"reviewedOn\":\"" + LocalDate.now().plusDays(1) + "\"}";
        mvc.perform(post("/api/admin/knowledge/1/review").contentType(MediaType.APPLICATION_JSON).content(future))
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(service);
    }
}
