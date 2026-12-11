package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.dto.ClassStudentAssignRequest;
import com.sms.dto.SchoolClassSaveRequest;
import com.sms.entity.SchoolClass;
import com.sms.security.RequireRole;
import com.sms.service.admin.AdminClassService;
import com.sms.vo.ClassStudentVO;
import com.sms.vo.SchoolClassVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/classes")
@RequireRole({"ADMIN"})
public class AdminClassController {
    private final AdminClassService service;
    public AdminClassController(AdminClassService service) { this.service = service; }

    @GetMapping
    public Result<Page<SchoolClassVO>> list(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String keyword) {
        return Result.success(service.list(page, size, keyword));
    }

    @PostMapping
    public Result<SchoolClass> create(@Valid @RequestBody SchoolClassSaveRequest request) {
        return Result.success(service.save(null, request));
    }

    @PutMapping("/{id}")
    public Result<SchoolClass> update(@PathVariable Long id, @Valid @RequestBody SchoolClassSaveRequest request) {
        return Result.success(service.save(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id); return Result.success();
    }

    @GetMapping("/students")
    public Result<Page<ClassStudentVO>> candidates(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String keyword) {
        return Result.success(service.candidates(page, size, keyword));
    }

    @GetMapping("/{id}/students")
    public Result<Page<ClassStudentVO>> members(@PathVariable Long id, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String keyword) {
        return Result.success(service.members(id, page, size, keyword));
    }

    @PutMapping("/{id}/students/{studentId}")
    public Result<Void> assign(@PathVariable Long id, @PathVariable Long studentId,
                              @Valid @RequestBody ClassStudentAssignRequest request) {
        service.assign(id, studentId, request.getExpectedClassId()); return Result.success();
    }

    @DeleteMapping("/{id}/students/{studentId}")
    public Result<Void> remove(@PathVariable Long id, @PathVariable Long studentId) {
        service.remove(id, studentId); return Result.success();
    }
}
