package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.dto.AdminAuditLogQuery;
import com.sms.security.RequireRole;
import com.sms.service.admin.AdminAuditLogService;
import com.sms.vo.AdminAuditLogVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequireRole({"ADMIN"})
public class AdminAuditLogController {
    private final AdminAuditLogService service;
    public AdminAuditLogController(AdminAuditLogService service){this.service=service;}
    @GetMapping
    public Result<Page<AdminAuditLogVO>> list(@Valid @ModelAttribute AdminAuditLogQuery query){return Result.success(service.list(query));}
    @GetMapping("/actions")
    public Result<List<String>> actions(){return Result.success(service.actions());}
}
