package com.sms.controller;

import com.sms.common.Result;
import com.sms.dto.ChatSendRequest;
import com.sms.entity.ChatMessage;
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
        return Result.success(chatService.send(UserContext.getUserId(), req.getContent()));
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
