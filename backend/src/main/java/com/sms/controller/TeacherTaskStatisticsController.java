package com.sms.controller;

import com.sms.common.Result;
import com.sms.security.RequireRole;
import com.sms.service.teacher.TeacherTaskStatisticsService;
import com.sms.vo.TeacherTaskStatisticsVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/teacher/tasks")
@RequireRole({"COUNSELOR"})
public class TeacherTaskStatisticsController {
    private final TeacherTaskStatisticsService service;
    public TeacherTaskStatisticsController(TeacherTaskStatisticsService service) {this.service=service;}
    @GetMapping("/{id}/statistics")
    public Result<TeacherTaskStatisticsVO> statistics(@PathVariable Long id) {
        return Result.success(service.statistics(id));
    }
}
