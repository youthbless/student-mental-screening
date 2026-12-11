package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.dto.*;
import com.sms.entity.HelpResource;
import com.sms.security.RequireRole;
import com.sms.service.admin.HelpResourceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/resources")
@RequireRole({"ADMIN"})
public class AdminResourceController {
    private final HelpResourceService service;
    public AdminResourceController(HelpResourceService service){this.service=service;}
    @GetMapping
    public Result<Page<HelpResource>> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size,
            @RequestParam(required=false) String keyword,@RequestParam(required=false) Boolean enabled) {
        return Result.success(service.list(page,size,keyword,enabled));
    }
    @GetMapping("/{id}")
    public Result<HelpResource> detail(@PathVariable Long id){return Result.success(service.detail(id));}
    @PostMapping
    public Result<HelpResource> create(@Valid @RequestBody HelpResourceSaveRequest request){return Result.success(service.save(null,request));}
    @PutMapping("/{id}")
    public Result<HelpResource> update(@PathVariable Long id,@Valid @RequestBody HelpResourceSaveRequest request){return Result.success(service.save(id,request));}
    @PutMapping("/{id}/status")
    public Result<HelpResource> status(@PathVariable Long id,@Valid @RequestBody HelpResourceStatusRequest request){return Result.success(service.setStatus(id,request));}
}
