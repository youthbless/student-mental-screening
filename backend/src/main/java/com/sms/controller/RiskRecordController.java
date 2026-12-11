package com.sms.controller;

import com.sms.common.Result;
import com.sms.dto.ReviewRequest;
import com.sms.security.RequireRole;
import com.sms.service.teacher.RiskRecordService;
import com.sms.vo.RiskRecordVO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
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
@RequireRole({"COUNSELOR"})
public class RiskRecordController {

    private final RiskRecordService riskRecordService;

    public RiskRecordController(RiskRecordService riskRecordService) {
        this.riskRecordService = riskRecordService;
    }

    @GetMapping("/list")
    public Result<List<RiskRecordVO>> list(@RequestParam(required = false) String status) {
        return Result.success(riskRecordService.list(status));
    }
    @GetMapping("/page")
    public Result<Page<RiskRecordVO>> page(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size,
            @RequestParam(required=false) String status,@RequestParam(required=false) Long taskId,
            @RequestParam(required=false) String keyword) {
        return Result.success(riskRecordService.page(page,size,status,taskId,keyword));
    }
    @GetMapping("/{id}/evidence")
    public Result<RiskRecordVO> evidence(@PathVariable Long id) {
        return Result.success(riskRecordService.evidence(id));
    }

    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody ReviewRequest req) {
        riskRecordService.review(id, req);
        return Result.success();
    }
}
