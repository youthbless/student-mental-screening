package com.sms.controller;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.dto.ChatSendRequest;
import com.sms.security.CurrentUser;
import com.sms.security.RateLimiter;
import com.sms.security.UserContext;
import com.sms.service.ChatService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatControllerCrisisTest {
    private static final long USER_ID = 8804411L;

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    void crisisReplyBypassesChatQuotaAndOrdinarySendDoesNot() {
        ChatService chat = mock(ChatService.class);
        when(chat.send(USER_ID, "我不想活了")).thenReturn("固定安全提示");
        ChatController controller = new ChatController(chat);
        UserContext.set(new CurrentUser(USER_ID, "student", "STUDENT", "学生", 0L));
        for (int i = 0; i < 20; i++) {
            assertTrue(RateLimiter.tryAcquire(USER_ID));
        }

        assertEquals("固定安全提示", controller.send(message("我不想活了")).getData());
        verify(chat).send(USER_ID, "我不想活了");

        BizException limited = assertThrows(BizException.class, () -> controller.send(message("今天有点累")));
        assertEquals(ResultCode.RATE_LIMITED.getCode(), limited.getCode());
        verify(chat, never()).send(eq(USER_ID), eq("今天有点累"));
    }

    private static ChatSendRequest message(String content) {
        ChatSendRequest request = new ChatSendRequest();
        request.setContent(content);
        return request;
    }
}
