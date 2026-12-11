package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.security.RateLimiter;
import com.sms.service.llm.FallbackTemplates;
import com.sms.service.llm.LlmService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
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
    private final ConsentService consentService;
    private final EncryptionKeys encryptionKeys;
    private final TransactionTemplate replyTx;

    public ChatService(ChatMessageMapper chatMessageMapper,
                       LlmService llmService,
                       ConsentService consentService,
                       EncryptionKeys encryptionKeys,
                       TransactionTemplate transactionTemplate) {
        this.chatMessageMapper = chatMessageMapper;
        this.llmService = llmService;
        this.consentService = consentService;
        this.encryptionKeys = encryptionKeys;
        this.replyTx = new TransactionTemplate(transactionTemplate.getTransactionManager());
    }

    public String send(Long userId, String content) {
        consentService.requireAgreed(userId);
        // 危机关键词的固定提示先于模型执行，且不占用聊天额度。产品若以后要把命中结果做成教师待办，须另定规则后再接入；
        // 这里不自动创建教师预警，也不让模型判断风险。
        boolean crisis = CrisisKeywords.matches(content);
        if (!crisis && !RateLimiter.tryAcquire(userId)) {
            throw new BizException(ResultCode.RATE_LIMITED);
        }
        if (crisis) {
            String reply = FallbackTemplates.empathyCrisis();
            replyTx.executeWithoutResult(status -> {
                saveMessage(userId, "USER", content);
                saveMessage(userId, "ASSISTANT", reply);
            });
            return reply;
        }
        // 保存用户消息（加密存储，密文绑定用户）
        ChatMessage userMsg = saveMessage(userId, "USER", content);

        // 查询对话历史（仅加载 LLM 所需的最近 N 条，减少不必要的 I/O 和解密开销）
        List<ChatMessage> dbHistory = chatMessageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .lt(ChatMessage::getId, userMsg.getId())
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + MAX_HISTORY_FOR_LLM));
        // 先取最近记录，再恢复时间顺序；不能先升序再 LIMIT。
        dbHistory = new ArrayList<>(dbHistory);
        Collections.reverse(dbHistory);
        // 去掉刚插入的当前用户消息（通过 ID 精确排除）
        Long currentMsgId = userMsg.getId();
        List<LlmService.ChatMessage> history = dbHistory.stream()
                .filter(m -> !m.getId().equals(currentMsgId))
                .map(m -> new LlmService.ChatMessage(m.getRole(), decryptContent(m.getContent(), m.getUserId())))
                .collect(Collectors.toList());

        // 调用 LLM（带上历史，限制条数）
        String reply = llmService.empathyReply(userId, content, history);

        Boolean saved = replyTx.execute(status -> {
            // 锁定原用户消息后再写回复；清空要么先删除使校验失败，要么等待本事务结束后删除全部。
            if (chatMessageMapper.selectForUpdate(currentMsgId, userId) == null) return false;
            saveMessage(userId, "ASSISTANT", reply);
            return true;
        });
        if (!Boolean.TRUE.equals(saved)) throw new BizException(ResultCode.CHAT_CLEARED);
        return reply;
    }

    private ChatMessage saveMessage(Long userId, String role, String plaintext) {
        ChatMessage message = new ChatMessage();
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(encryptionKeys.encryptForUser(plaintext, userId));
        message.setCreatedAt(LocalDateTime.now());
        chatMessageMapper.insert(message);
        return message;
    }

    /**
     * 分页查询聊天记录（新接口）
     */
    public List<ChatMessage> history(Long userId, int page, int size) {
        return history(userId, page, size, null);
    }

    public List<ChatMessage> history(Long userId, int page, int size, Long beforeId) {
        consentService.requireAgreed(userId);
        long offset = (long) (Math.max(1, page) - 1) * size;
        LambdaQueryWrapper<ChatMessage> query = new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId)
                .lt(beforeId != null, ChatMessage::getId, beforeId)
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + size + (beforeId == null ? " OFFSET " + offset : ""));
        List<ChatMessage> list = new ArrayList<>(chatMessageMapper.selectList(query));
        Collections.reverse(list);
        // 解密后返回
        list.forEach(m -> m.setContent(decryptContent(m.getContent(), m.getUserId())));
        return list;
    }

    /**
     * 查询最近最多 100 条记录（兼容旧接口）
     */
    public List<ChatMessage> history(Long userId) {
        return history(userId, 1, MAX_HISTORY_LIMIT);
    }

    /**
     * 清空当前用户的聊天记录
     */
    @Transactional
    public void clearHistory(Long userId) {
        chatMessageMapper.delete(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getUserId, userId));
    }

    /**
     * 解密内容。无版本前缀的旧明文原样返回；失败时不把异常正文写入日志。
     */
    private String decryptContent(String encrypted, Long userId) {
        try {
            return encryptionKeys.decryptForUser(encrypted, userId);
        } catch (EncryptionUtil.DecryptionException e) {
            log.warn("聊天记录解密失败");
            return "「此消息无法解密，可能使用了不同的加密密钥」";
        }
    }
}
