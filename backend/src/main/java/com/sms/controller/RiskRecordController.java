package com.sms.controller;

import com.sms.common.Result;
import com.sms.common.annotation.AuditLogAnnotation;
import com.sms.dto.ReviewRequest;
import com.sms.security.RequireRole;
import com.sms.service.RiskRecordService;
import com.sms.vo.RiskRecordVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/risk")
@RequireRole({"ADMIN", "COUNSELOR"})
public class RiskRecordController {

    private final RiskRecordService riskRecordService;

    public RiskRecordController(RiskRecordService riskRecordService) {
        this.riskRecordService = riskRecordService;
    }

    @GetMapping("/list")
    public Result<List<RiskRecordVO>> list(@RequestParam(required = false) String status) {
        return Result.success(riskRecordService.list(status));
    }

    @AuditLogAnnotation(action = "风险审核")
    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @RequestBody(required = false) ReviewRequest req) {
        String remark = req == null ? null : req.getReviewRemark();
        riskRecordService.review(id, remark);
        return Result.success();
    }
}
