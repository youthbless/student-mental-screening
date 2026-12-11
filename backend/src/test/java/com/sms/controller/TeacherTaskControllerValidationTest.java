package com.sms.controller;

import com.sms.common.GlobalExceptionHandler;
import com.sms.service.shared.ScreeningTaskService;
import com.sms.service.teacher.TeacherTaskResultService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class TeacherTaskControllerValidationTest {
    @Test
    void invalidPublicationIsRejectedAtHttpBoundary() throws Exception {
        var service = mock(ScreeningTaskService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new TeacherTaskController(service, mock(TeacherTaskResultService.class)))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        for (String body : new String[]{
                "{\"classId\":0,\"title\":\"筛查\",\"deadline\":\"2030-01-01 12:00:00\"}",
                "{\"classId\":1,\"title\":\"  \",\"deadline\":\"2030-01-01 12:00:00\"}",
                "{\"classId\":1,\"title\":\"筛查\"}"}) {
            mvc.perform(post("/api/teacher/tasks").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(service);
    }
}
