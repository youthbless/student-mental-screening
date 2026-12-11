package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.security.RequireRole;
import com.sms.service.teacher.TeacherClassService;
import com.sms.vo.TeacherClassVO;
import com.sms.vo.TeacherStudentVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teacher/classes")
@RequireRole({"COUNSELOR"})
public class TeacherClassController {
    private final TeacherClassService service;
    public TeacherClassController(TeacherClassService service) { this.service = service; }

    @GetMapping
    public Result<Page<TeacherClassVO>> list(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String keyword) {
        return Result.success(service.list(page, size, keyword));
    }

    @GetMapping("/{id}/students")
    public Result<Page<TeacherStudentVO>> members(@PathVariable Long id,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        return Result.success(service.members(id, page, size, keyword));
    }
}
