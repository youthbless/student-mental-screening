package com.sms.controller;

import com.sms.common.Result;
import com.sms.dto.KnowledgeAskRequest;
import com.sms.security.RequireRole;
import com.sms.security.UserContext;
import com.sms.service.student.StudentKnowledgeService;
import com.sms.vo.KnowledgeAnswerVO;
import com.sms.vo.KnowledgeEntryVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
@RequireRole({"STUDENT"})
public class StudentKnowledgeController {

    private final StudentKnowledgeService service;

    public StudentKnowledgeController(StudentKnowledgeService service) {
        this.service = service;
    }

    @GetMapping("/search")
    public Result<List<KnowledgeEntryVO>> search(@RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "10") int limit) {
        return Result.success(service.search(keyword, limit));
    }

    @PostMapping("/ask")
    public Result<KnowledgeAnswerVO> ask(@Valid @RequestBody KnowledgeAskRequest request) {
        Long userId = UserContext.getUserId();
        return Result.success(service.ask(userId, request.getContent()));
    }
}
