package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.security.UserContext;
import com.sms.security.RequireRole;
import com.sms.service.student.AssessmentService;
import com.sms.vo.AssessmentVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assessment")
@RequireRole({"STUDENT"})
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @GetMapping("/list")
    public Result<Page<AssessmentVO>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.success(assessmentService.list(UserContext.getUserId(), page, size));
    }

    @GetMapping("/latest")
    public Result<AssessmentVO> latest() {
        return Result.success(assessmentService.latest(UserContext.getUserId()));
    }

    @GetMapping("/{id}")
    public Result<AssessmentVO> get(@PathVariable Long id) {
        return Result.success(assessmentService.get(UserContext.getUserId(), id));
    }
}
