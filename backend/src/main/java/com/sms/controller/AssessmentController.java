package com.sms.controller;

import com.sms.common.Result;
import com.sms.security.UserContext;
import com.sms.service.AssessmentService;
import com.sms.vo.AssessmentVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/assessment")
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @GetMapping("/list")
    public Result<List<AssessmentVO>> list() {
        return Result.success(assessmentService.list(UserContext.getUserId()));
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
