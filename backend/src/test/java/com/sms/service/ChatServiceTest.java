package com.sms.service;

import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.service.llm.LlmService;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ChatService 单元测试 — 重点验证聊天历史过滤逻辑的正确性。
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ChatMessageMapper chatMessageMapper;

    @Mock
    private LlmService llmService;

    @Mock
    private ConsentService consentService;

    @Captor
    private ArgumentCaptor<List<LlmService.ChatMessage>> historyCaptor;

    private static final String KEY = "test-secret-key-that-is-at-least-32-bytes-long-for-testing";
    private ChatService chatService;

    @BeforeEach
    void setUp() {
        chatService = new ChatService(chatMessageMapper, llmService, consentService, EncryptionKeys.forTests(KEY));
        lenient().when(llmService.empathyReply(anyLong(), anyString(), anyList()))
                .thenReturn("mock reply");
    }

    @Test
    @DisplayName("发送消息时，历史记录应排除当前消息（通过ID）")
    void send_shouldExcludeCurrentMessageById() {
        // 模拟：数据库返回3条记录（包含刚插入的当前消息）
        ChatMessage olderMsg = msg(1L, "USER", "你好");
        ChatMessage currentMsg = msg(2L, "USER", "最近心情不好"); // 当前消息
        ChatMessage assistantMsg = msg(3L, "ASSISTANT", "我理解你的感受");

        when(chatMessageMapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(2L); // 模拟数据库生成ID
            return 1;
        });
        when(chatMessageMapper.selectList(any())).thenReturn(Arrays.asList(olderMsg, currentMsg, assistantMsg));

        chatService.send(1L, "最近心情不好");

        verify(llmService).empathyReply(eq(1L), eq("最近心情不好"), historyCaptor.capture());
        List<LlmService.ChatMessage> history = historyCaptor.getValue();

        // 历史记录应包含 olderMsg 和 assistantMsg，不包含 currentMsg
        assertEquals(2, history.size());
        assertTrue(history.stream().anyMatch(m -> "你好".equals(m.getContent())));
        assertTrue(history.stream().anyMatch(m -> "我理解你的感受".equals(m.getContent())));
        assertFalse(history.stream().anyMatch(m -> m.getContent().equals("最近心情不好") && "USER".equals(m.getRole())));
    }

    @Test
    @DisplayName("发送相同文本两次，两条消息都应出现在历史中（回归测试）")
    void send_sameTextTwice_shouldKeepBothInHistory() {
        // 第一次发送
        when(chatMessageMapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(100L);
            return 1;
        });
        when(chatMessageMapper.selectList(any())).thenReturn(Collections.emptyList());
        chatService.send(1L, "你好");

        // 第二次发送相同文本
        ChatMessage firstUserMsg = msg(100L, "USER", "你好");
        ChatMessage firstReply = msg(101L, "ASSISTANT", "mock reply");
        ChatMessage secondUserMsg = msg(102L, "USER", "你好"); // 当前消息

        when(chatMessageMapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(102L);
            return 1;
        });
        when(chatMessageMapper.selectList(any())).thenReturn(Arrays.asList(firstUserMsg, firstReply, secondUserMsg));

        chatService.send(1L, "你好");

        verify(llmService, times(2)).empathyReply(eq(1L), eq("你好"), historyCaptor.capture());
        List<LlmService.ChatMessage> history = historyCaptor.getValue();

        // 应包含第一次的 USER 和 ASSISTANT，排除第二次的 USER（当前消息）
        assertEquals(2, history.size());
        assertTrue(history.stream().anyMatch(m -> m.getContent().equals("你好") && "USER".equals(m.getRole())));
        assertTrue(history.stream().anyMatch(m -> m.getContent().equals("mock reply") && "ASSISTANT".equals(m.getRole())));
    }

    @Test
    @DisplayName("发送消息时，历史记录应包含ASSISTANT消息")
    void send_shouldIncludeAssistantMessages() {
        ChatMessage userMsg = msg(1L, "USER", "你好");
        ChatMessage assistantMsg = msg(2L, "ASSISTANT", "你好呀");
        ChatMessage currentUserMsg = msg(3L, "USER", "再见");

        when(chatMessageMapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(3L);
            return 1;
        });
        when(chatMessageMapper.selectList(any())).thenReturn(Arrays.asList(userMsg, assistantMsg, currentUserMsg));

        chatService.send(1L, "再见");

        verify(llmService).empathyReply(eq(1L), eq("再见"), historyCaptor.capture());
        List<LlmService.ChatMessage> history = historyCaptor.getValue();

        assertEquals(2, history.size());
        assertTrue(history.stream().anyMatch(m -> "ASSISTANT".equals(m.getRole())));
    }

    @Test
    @DisplayName("首次发送消息时，历史记录应为空")
    void send_firstMessage_shouldHaveEmptyHistory() {
        when(chatMessageMapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            ChatMessage m = inv.getArgument(0);
            m.setId(1L);
            return 1;
        });
        when(chatMessageMapper.selectList(any())).thenReturn(Collections.emptyList());

        chatService.send(1L, "你好");

        verify(llmService).empathyReply(eq(1L), eq("你好"), historyCaptor.capture());
        List<LlmService.ChatMessage> history = historyCaptor.getValue();

        assertTrue(history.isEmpty());
    }

    @Test
    @DisplayName("危机关键词返回固定安全提示，不调用模型")
    void send_crisisKeywordSkipsModelAndStoresBoundCiphertext() {
        String reply = chatService.send(1L, "我不想活了");

        assertTrue(reply.contains("12356"));
        verifyNoInteractions(llmService);
        ArgumentCaptor<ChatMessage> saved = ArgumentCaptor.forClass(ChatMessage.class);
        verify(chatMessageMapper, times(2)).insert(saved.capture());
        ChatMessage user = saved.getAllValues().get(0);
        ChatMessage assistant = saved.getAllValues().get(1);
        assertEquals("USER", user.getRole());
        assertEquals("ASSISTANT", assistant.getRole());
        assertTrue(user.getContent().startsWith("v1:"));
        assertFalse(user.getContent().contains("不想活"));
        EncryptionKeys keys = EncryptionKeys.forTests(KEY);
        assertEquals("我不想活了", keys.decryptForUser(user.getContent(), 1L));
        assertEquals(reply, keys.decryptForUser(assistant.getContent(), 1L));
        assertThrows(EncryptionUtil.DecryptionException.class, () -> keys.decryptForUser(user.getContent(), 2L));
    }

    private ChatMessage msg(Long id, String role, String content) {
        ChatMessage m = new ChatMessage();
        m.setId(id);
        m.setUserId(1L);
        m.setRole(role);
        m.setContent(content);
        m.setCreatedAt(LocalDateTime.now());
        return m;
    }
}

