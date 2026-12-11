package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.GlobalExceptionHandler;
import com.sms.dto.AdminAuditLogQuery;
import com.sms.service.admin.AdminAuditLogService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AdminAuditLogControllerValidationTest {
    @Test
    void invalidQueryIsRejectedAtHttpBoundaryBeforeService() throws Exception {
        var service = mock(AdminAuditLogService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new AdminAuditLogController(service))
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        mvc.perform(get("/api/admin/audit-logs").param("page", "0")).andExpect(jsonPath("$.code").value(400));
        mvc.perform(get("/api/admin/audit-logs").param("size", "51")).andExpect(jsonPath("$.code").value(400));
        mvc.perform(get("/api/admin/audit-logs").param("operatorId", "0")).andExpect(jsonPath("$.code").value(400));
        mvc.perform(get("/api/admin/audit-logs").param("operatorKeyword", "字".repeat(51))).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(service);

        when(service.list(any(AdminAuditLogQuery.class))).thenReturn(new Page<>(1, 10));
        mvc.perform(get("/api/admin/audit-logs").param("page", "1").param("size", "50"))
                .andExpect(jsonPath("$.code").value(200));
        verify(service).list(any(AdminAuditLogQuery.class));
    }
}
