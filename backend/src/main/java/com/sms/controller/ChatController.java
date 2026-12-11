package com.sms.controller;

import com.sms.common.BizException;
import com.sms.common.Result;
import com.sms.common.ResultCode;
import com.sms.dto.ChatSendRequest;
import com.sms.entity.ChatMessage;
import com.sms.security.UserContext;
import com.sms.security.RequireRole;
import com.sms.service.student.ChatService;
import com.sms.vo.ChatMessageVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/chat")
@RequireRole({"STUDENT"})
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/send")
    public Result<String> send(@Valid @RequestBody ChatSendRequest req) {
        // 危机关键词的固定回复和聊天限流都在 ChatService 内处理。
        return Result.success(chatService.send(UserContext.getUserId(), req.getContent()));
    }

    @GetMapping("/history")
    public Result<List<ChatMessageVO>> history(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long beforeId) {
        // 分页参数校验
        if (page < 1) page = 1;
        if (size < 1 || size > 50) size = 20;
        if (beforeId != null && beforeId < 1) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "历史记录游标须大于 0");
        }
        List<ChatMessage> records = chatService.history(UserContext.getUserId(), page, size, beforeId);
        return Result.success(records.stream().map(ChatMessageVO::from).toList());
    }

    @DeleteMapping("/history")
    public Result<Void> clearHistory() {
        chatService.clearHistory(UserContext.getUserId());
        return Result.success(null);
    }
}
