package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.dto.*;
import com.sms.entity.KnowledgeVersion;
import com.sms.security.RequireRole;
import com.sms.service.admin.AdminKnowledgeService;
import com.sms.vo.KnowledgeArticleVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/knowledge")
@RequireRole({"ADMIN"})
public class AdminKnowledgeController {
    private final AdminKnowledgeService service;
    public AdminKnowledgeController(AdminKnowledgeService service) { this.service=service; }
    @GetMapping
    public Result<Page<KnowledgeArticleVO>> list(@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int size, @RequestParam(required=false) String keyword,
            @RequestParam(required=false) Boolean enabled) {
        return Result.success(service.list(page,size,keyword,enabled));
    }
    @GetMapping("/{id}")
    public Result<KnowledgeArticleVO> detail(@PathVariable Long id) { return Result.success(service.detail(id)); }
    @PostMapping
    public Result<KnowledgeArticleVO> create(@Valid @RequestBody KnowledgeSaveRequest request) { return Result.success(service.save(null,request)); }
    @PutMapping("/{id}")
    public Result<KnowledgeArticleVO> update(@PathVariable Long id,@Valid @RequestBody KnowledgeSaveRequest request) { return Result.success(service.save(id,request)); }
    @PostMapping("/{id}/review")
    public Result<KnowledgeArticleVO> review(@PathVariable Long id,@Valid @RequestBody KnowledgeReviewRequest request) { return Result.success(service.recordReview(id,request)); }
    @PutMapping("/{id}/status")
    public Result<KnowledgeArticleVO> status(@PathVariable Long id,@Valid @RequestBody KnowledgeStatusRequest request) { return Result.success(service.setStatus(id,request)); }
    @GetMapping("/{id}/versions")
    public Result<Page<KnowledgeVersion>> versions(@PathVariable Long id,@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int size) { return Result.success(service.history(id,page,size)); }
}
