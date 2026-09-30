package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.security.EncryptionUtil;
import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.service.llm.LlmService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ChatService {

    /** 传给 LLM 的最大历史条数（与前端分页一致） */
    private static final int MAX_HISTORY_FOR_LLM = 20;
    /** 历史记录全量查询上限 */
    private static final int MAX_HISTORY_LIMIT = 100;

    private final ChatMessageMapper chatMessageMapper;
    private final LlmService llmService;
    private final SecretKey encryptionKey;

    public ChatService(ChatMessageMapper chatMessageMapper,
                       LlmService llmService,
                       @Value("${sms.encryption.key}") String encryptionKeyStr) {
        this.chatMessageMapper = chatMessageMapper;
        this.llmService = llmService;
        this.encryptionKey = EncryptionUtil.deriveKey(encryptionKeyStr);
    }

    public String send(Long userId, String content) {
        // 保存用户消息（加密存储）
        ChatMessage userMsg = new ChatMessage();
        userMsg.setUserId(userId);
        userMsg.setRole("USER");
        userMsg.setContent(EncryptionUtil.encrypt(content, encryptionKey));
        userMsg.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(userMsg);

        // 查询对话历史（仅加载 LLM 所需的最近 N 条，减少不必要的 I/O 和解密开销）
        List<ChatMessage> dbHistory = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .orderByAsc(ChatMessage::getId)
                .last("LIMIT " + MAX_HISTORY_FOR_LLM));
        // 去掉刚插入的当前用户消息（通过 ID 精确排除）
        Long currentMsgId = userMsg.getId();
        List<LlmService.ChatMessage> history = dbHistory.stream()
                .filter(m -> !m.getId().equals(currentMsgId))
                .map(m -> new LlmService.ChatMessage(m.getRole(), decryptContent(m.getContent())))
                .collect(Collectors.toList());

        // 调用 LLM（带上历史，限制条数）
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

    /**
     * 分页查询聊天记录（新接口）
     */
    public List<ChatMessage> history(Long userId, int page, int size) {
        int offset = (page - 1) * size;
        List<ChatMessage> list = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .orderByAsc(ChatMessage::getId)
                .last("LIMIT " + size + " OFFSET " + offset));
        // 解密后返回
        list.forEach(m -> m.setContent(decryptContent(m.getContent())));
        return list;
    }

    /**
     * 查询全部聊天记录（兼容旧接口，供 LLM 上下文使用）
     */
    public List<ChatMessage> history(Long userId) {
        return history(userId, 1, MAX_HISTORY_LIMIT);
    }

    /**
     * 清空当前用户的聊天记录
     */
    public void clearHistory(Long userId) {
        chatMessageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId));
    }

    /**
     * 解密内容，失败时返回友好提示
     */
    private String decryptContent(String encrypted) {
        if (encrypted == null || encrypted.isEmpty()) {
            return encrypted;
        }
        // 判断是否为加密格式
        if (!EncryptionUtil.isEncrypted(encrypted)) {
            // 非加密数据（旧数据或明文），直接返回
            return encrypted;
        }
        try {
            return EncryptionUtil.decrypt(encrypted, encryptionKey);
        } catch (EncryptionUtil.DecryptionException e) {
            log.warn("聊天记录解密失败: {}", e.getMessage());
            return "「此消息无法解密，可能使用了不同的加密密钥」";
        }
    }
}
