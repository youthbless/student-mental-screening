package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.dto.AdminPasswordResetRequest;
import com.sms.dto.AdminUserCreateRequest;
import com.sms.dto.AdminUserRoleRequest;
import com.sms.dto.AdminUserStatusRequest;
import com.sms.security.RequireRole;
import com.sms.service.admin.AdminUserService;
import com.sms.vo.UserVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@RequireRole({"ADMIN"})
public class AdminUserController {
    private final AdminUserService service;

    public AdminUserController(AdminUserService service) { this.service = service; }

    @GetMapping
    public Result<Page<UserVO>> list(@RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "10") int size,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) String role,
                                    @RequestParam(required = false) Boolean enabled) {
        return Result.success(service.list(page, size, keyword, role, enabled));
    }

    @PostMapping
    public Result<UserVO> create(@Valid @RequestBody AdminUserCreateRequest request) {
        return Result.success(service.create(request));
    }

    @PutMapping("/{id}/status")
    public Result<UserVO> status(@PathVariable Long id, @Valid @RequestBody AdminUserStatusRequest request) {
        return Result.success(service.setEnabled(id, request.getEnabled()));
    }

    @PutMapping("/{id}/role")
    public Result<UserVO> role(@PathVariable Long id, @Valid @RequestBody AdminUserRoleRequest request) {
        return Result.success(service.setRole(id, request.getRole(), request.getStudentNo()));
    }

    @PostMapping("/{id}/password")
    public Result<Void> password(@PathVariable Long id, @Valid @RequestBody AdminPasswordResetRequest request) {
        service.resetPassword(id, request.getPassword());
        return Result.success(null);
    }
}
