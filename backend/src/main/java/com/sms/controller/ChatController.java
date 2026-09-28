package com.sms.controller;

import com.sms.common.BizException;
import com.sms.common.Result;
import com.sms.common.ResultCode;
import com.sms.dto.ChatSendRequest;
import com.sms.entity.ChatMessage;
import com.sms.security.RateLimiter;
import com.sms.security.UserContext;
import com.sms.service.ChatService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/send")
    public Result<String> send(@Valid @RequestBody ChatSendRequest req) {
        Long userId = UserContext.getUserId();
        // 限流校验：每用户每分钟最多 20 次
        if (!RateLimiter.tryAcquire(userId)) {
            throw new BizException(ResultCode.RATE_LIMITED);
        }
        return Result.success(chatService.send(userId, req.getContent()));
    }

    @GetMapping("/history")
    public Result<List<ChatMessage>> history() {
        return Result.success(chatService.history(UserContext.getUserId()));
    }

    @DeleteMapping("/history")
    public Result<Void> clearHistory() {
        chatService.clearHistory(UserContext.getUserId());
        return Result.success(null);
    }
}
