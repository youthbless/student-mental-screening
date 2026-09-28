package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.security.EncryptionUtil;
import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.service.llm.LlmService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private final ChatMessageMapper chatMessageMapper;
    private final LlmService llmService;
    private final SecretKey encryptionKey;

    public ChatService(ChatMessageMapper chatMessageMapper,
                       LlmService llmService,
                       @Value("${jwt.secret}") String jwtSecret) {
        this.chatMessageMapper = chatMessageMapper;
        this.llmService = llmService;
        this.encryptionKey = EncryptionUtil.deriveKey(jwtSecret);
    }

    public String send(Long userId, String content) {
        // 保存用户消息（加密存储）
        ChatMessage userMsg = new ChatMessage();
        userMsg.setUserId(userId);
        userMsg.setRole("USER");
        userMsg.setContent(EncryptionUtil.encrypt(content, encryptionKey));
        userMsg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(userMsg);

        // 查询对话历史（解密后使用）
        List<ChatMessage> dbHistory = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .orderByAsc(ChatMessage::getId)
                .last("LIMIT 100"));
        // 去掉刚插入的当前用户消息（通过 ID 精确排除）
        Long currentMsgId = userMsg.getId();
        List<LlmService.ChatMessage> history = dbHistory.stream()
                .filter(m -> !m.getId().equals(currentMsgId))
                .map(m -> new LlmService.ChatMessage(m.getRole(), decryptContent(m.getContent())))
                .collect(Collectors.toList());

        // 调用 LLM（带上历史）
        String reply = llmService.empathyReply(userId, content, history);

        // 保存 AI 回复（加密存储）
        ChatMessage assistantMsg = new ChatMessage();
        assistantMsg.setUserId(userId);
        assistantMsg.setRole("ASSISTANT");
        assistantMsg.setContent(EncryptionUtil.encrypt(reply, encryptionKey));
        assistantMsg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(assistantMsg);
        return reply;
    }

    public List<ChatMessage> history(Long userId) {
        List<ChatMessage> list = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .orderByAsc(ChatMessage::getId)
                .last("LIMIT 100"));
        // 解密后返回
        list.forEach(m -> m.setContent(decryptContent(m.getContent())));
        return list;
    }

    /**
     * 清空当前用户的聊天记录
     */
    public void clearHistory(Long userId) {
        chatMessageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId));
    }

    private String decryptContent(String encrypted) {
        if (encrypted == null || encrypted.isEmpty()) {
            return encrypted;
        }
        try {
            return EncryptionUtil.decrypt(encrypted, encryptionKey);
        } catch (Exception e) {
            // 解密失败时返回原文（兼容未加密的旧数据）
            return encrypted;
        }
    }
}
