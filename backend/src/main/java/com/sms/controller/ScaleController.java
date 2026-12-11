package com.sms.controller;

import com.sms.common.Result;
import com.sms.dto.Question;
import com.sms.dto.ScaleSubmitRequest;
import com.sms.security.UserContext;
import com.sms.security.RequireRole;
import com.sms.service.student.ScaleBatchService;
import com.sms.service.student.ScaleService;
import com.sms.vo.AssessmentVO;
import com.sms.vo.ScreeningBatchVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/scale")
@RequireRole({"STUDENT"})
public class ScaleController {

    private final ScaleService scaleService;
    private final ScaleBatchService batchService;

    public ScaleController(ScaleService scaleService, ScaleBatchService batchService) {
        this.scaleService = scaleService;
        this.batchService = batchService;
    }

    @GetMapping("/questions/{type}")
    public Result<List<Question>> questions(@PathVariable String type) {
        return Result.success(scaleService.questions(type));
    }

    @PostMapping("/submit")
    public Result<AssessmentVO> submit(@Valid @RequestBody ScaleSubmitRequest req) {
        return Result.success(scaleService.submit(UserContext.getUserId(), req));
    }

    @GetMapping("/batch/{batchId}")
    public Result<ScreeningBatchVO> batch(@PathVariable String batchId) {
        return Result.success(batchService.batch(UserContext.getUserId(), batchId));
    }
}
