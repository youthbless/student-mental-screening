package com.sms.controller;

import com.sms.common.GlobalExceptionHandler;
import com.sms.service.admin.HelpResourceService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.LocalDate;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AdminResourceControllerValidationTest {
    @Test
    void invalidResourceRequestsAreRejectedAtHttpBoundary() throws Exception {
        var service = mock(HelpResourceService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new AdminResourceController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        for (String body : new String[]{
                "{\"resourceName\":\"资源\",\"contact\":\"  \",\"description\":\"说明\"}",
                "{\"resourceName\":\"资源\",\"contact\":\"联系方式\",\"description\":\"" + "字".repeat(1001) + "\"}"}) {
            mvc.perform(post("/api/admin/resources").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(jsonPath("$.code").value(400));
        }
        for (String body : new String[]{
                "{\"expectedRevision\":1}",
                "{\"expectedRevision\":1,\"enabled\":true,\"verifiedOn\":\"" + LocalDate.now().plusDays(1) + "\"}"}) {
            mvc.perform(put("/api/admin/resources/1/status").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(service);
    }
}
