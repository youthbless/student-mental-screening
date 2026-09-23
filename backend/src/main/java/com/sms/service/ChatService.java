package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.service.llm.LlmService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private final ChatMessageMapper chatMessageMapper;
    private final LlmService llmService;

    public ChatService(ChatMessageMapper chatMessageMapper, LlmService llmService) {
        this.chatMessageMapper = chatMessageMapper;
        this.llmService = llmService;
    }

    public String send(Long userId, String content) {
        // 保存用户消息
        ChatMessage userMsg = new ChatMessage();
        userMsg.setUserId(userId);
        userMsg.setRole("USER");
        userMsg.setContent(content);
        userMsg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(userMsg);

        // 查询对话历史并转换为 LlmService 需要的格式
        List<ChatMessage> dbHistory = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .orderByAsc(ChatMessage::getId)
                .last("LIMIT 100"));
        // 去掉刚插入的当前用户消息（只传历史，不重复传当前消息）
        List<LlmService.ChatMessage> history = dbHistory.stream()
                .filter(m -> !m.getContent().equals(content) || !m.getRole().equals("USER"))
                .map(m -> new LlmService.ChatMessage(m.getRole(), m.getContent()))
                .collect(Collectors.toList());

        // 调用 LLM（带上历史）
        String reply = llmService.empathyReply(userId, content, history);

        // 保存 AI 回复
        ChatMessage assistantMsg = new ChatMessage();
        assistantMsg.setUserId(userId);
        assistantMsg.setRole("ASSISTANT");
        assistantMsg.setContent(reply);
        assistantMsg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(assistantMsg);
        return reply;
    }

    public List<ChatMessage> history(Long userId) {
        return chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .orderByAsc(ChatMessage::getId)
                .last("LIMIT 100"));
    }

    /**
     * 清空当前用户的聊天记录
     */
    public void clearHistory(Long userId) {
        chatMessageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId));
    }
}
