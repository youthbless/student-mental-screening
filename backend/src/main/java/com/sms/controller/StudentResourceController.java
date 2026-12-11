package com.sms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.Result;
import com.sms.security.RequireRole;
import com.sms.service.admin.HelpResourceService;
import com.sms.vo.HelpResourceVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/student/resources")
@RequireRole({"STUDENT"})
public class StudentResourceController {
    private final HelpResourceService service;
    public StudentResourceController(HelpResourceService service){this.service=service;}
    @GetMapping
    public Result<Page<HelpResourceVO>> list(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        return Result.success(service.studentList(page,size));
    }
}
