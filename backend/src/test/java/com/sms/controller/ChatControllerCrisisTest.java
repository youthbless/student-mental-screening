package com.sms.controller;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.dto.ChatSendRequest;
import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.security.CurrentUser;
import com.sms.security.RateLimiter;
import com.sms.security.UserContext;
import com.sms.service.student.ChatService;
import com.sms.service.shared.ConsentService;
import com.sms.service.llm.FallbackTemplates;
import com.sms.service.llm.LlmService;
import com.sms.utils.EncryptionKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 危机关键词判断和聊天限流都在 ChatService 内，控制器直接把请求交给服务。 */
class ChatControllerCrisisTest {
    private static final long USER_ID = 8804411L;
    private static final String KEY = "test-secret-key-that-is-at-least-32-bytes-long-for-testing";

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    void crisisReplyBypassesChatQuotaAndOrdinarySendDoesNot() {
        ChatMessageMapper mapper = mock(ChatMessageMapper.class);
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        ChatService chat = new ChatService(mapper, mock(LlmService.class), mock(ConsentService.class),
                EncryptionKeys.forTests(KEY), new TransactionTemplate(transactionManager));
        ChatController controller = new ChatController(chat);
        UserContext.set(new CurrentUser(USER_ID, "student", "STUDENT", "学生", 0L));
        for (int i = 0; i < 20; i++) {
            assertTrue(RateLimiter.tryAcquire(USER_ID));
        }

        assertEquals(FallbackTemplates.empathyCrisis(), controller.send(message("我不想活了")).getData());
        verify(mapper, times(2)).insert(any(ChatMessage.class));

        BizException limited = assertThrows(BizException.class, () -> controller.send(message("今天有点累")));
        assertEquals(ResultCode.RATE_LIMITED.getCode(), limited.getCode());
        verify(mapper, times(2)).insert(any(ChatMessage.class));
    }

    private static ChatSendRequest message(String content) {
        ChatSendRequest request = new ChatSendRequest();
        request.setContent(content);
        return request;
    }
}
