package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.dto.ScreeningTaskPublishRequest;
import com.sms.security.RequireRole;
import com.sms.service.shared.ScreeningTaskService;
import com.sms.service.teacher.TeacherTaskResultService;
import com.sms.vo.ScreeningTaskVO;
import com.sms.vo.TeacherTaskResultVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teacher/tasks")
@RequireRole({"COUNSELOR"})
public class TeacherTaskController {
    private final ScreeningTaskService service;
    private final TeacherTaskResultService results;
    public TeacherTaskController(ScreeningTaskService service, TeacherTaskResultService results) {
        this.service=service; this.results=results;
    }
    @PostMapping
    public Result<Long> publish(@Valid @RequestBody ScreeningTaskPublishRequest request) {
        return Result.success(service.publish(request));
    }
    @GetMapping
    public Result<Page<ScreeningTaskVO>> list(@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int size,@RequestParam(required=false) Long classId) {
        return Result.success(service.teacherList(page,size,classId));
    }
    @GetMapping("/{id}/results")
    public Result<Page<TeacherTaskResultVO>> results(@PathVariable Long id,
            @RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="10") int size,
            @RequestParam(required=false) String keyword) {
        return Result.success(results.results(id,page,size,keyword));
    }
}
