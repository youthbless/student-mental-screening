package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.security.*;
import com.sms.service.shared.ScreeningTaskService;
import com.sms.vo.StudentTaskVO;
import com.sms.vo.ScreeningIntakeVO;
import com.sms.dto.ScreeningIntakeRequest;
import com.sms.dto.ScreeningSharingRequest;
import com.sms.service.student.ScreeningIntakeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student/tasks")
@RequireRole({"STUDENT"})
public class StudentTaskController {
    private final ScreeningTaskService service;
    private final ScreeningIntakeService intakes;
    public StudentTaskController(ScreeningTaskService service,ScreeningIntakeService intakes) { this.service=service; this.intakes=intakes; }
    @GetMapping("/{id}/intake")
    public Result<ScreeningIntakeVO> intake(@PathVariable Long id) {
        return Result.success(intakes.get(UserContext.getUserId(),id));
    }
    @PutMapping("/{id}/intake")
    public Result<ScreeningIntakeVO> saveIntake(@PathVariable Long id,@Valid @RequestBody ScreeningIntakeRequest req) {
        return Result.success(intakes.save(UserContext.getUserId(),id,req));
    }
    @PutMapping("/{id}/sharing")
    public Result<Void> sharing(@PathVariable Long id,@Valid @RequestBody ScreeningSharingRequest req) {
        intakes.sharing(UserContext.getUserId(),id,req.getShareSummary()); return Result.success();
    }
    @GetMapping
    public Result<Page<StudentTaskVO>> list(@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int size) {
        return Result.success(service.studentList(UserContext.getUserId(),page,size));
    }
    @GetMapping("/{id}")
    public Result<StudentTaskVO> detail(@PathVariable Long id) {
        return Result.success(service.studentTask(UserContext.getUserId(),id));
    }
}
