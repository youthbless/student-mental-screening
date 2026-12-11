package com.sms.controller;

import com.sms.common.GlobalExceptionHandler;
import com.sms.service.student.StudentKnowledgeService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class StudentKnowledgeControllerValidationTest {
    @Test
    void invalidQuestionsAreRejectedAtHttpBoundary() throws Exception {
        var service = mock(StudentKnowledgeService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new StudentKnowledgeController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        for (String content : new String[]{"", "   ", "字".repeat(501)}) {
            mvc.perform(post("/api/knowledge/ask").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"content\":\"" + content + "\"}"))
                    .andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(service);
    }
}
