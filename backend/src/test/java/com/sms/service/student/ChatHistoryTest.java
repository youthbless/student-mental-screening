package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.entity.ChatMessage;
import com.sms.mapper.ChatMessageMapper;
import com.sms.service.llm.LlmService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChatHistoryTest {
    private static final String KEY = "history-regression-test-encryption-key";
    private ChatMessageMapper mapper;
    private LlmService llm;
    private ConsentService consent;
    private ChatService service;

    @BeforeAll
    static void initTable() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), ChatMessage.class);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(ChatMessageMapper.class);
        llm = mock(LlmService.class);
        consent = mock(ConsentService.class);
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(mapper.selectForUpdate(anyLong(), anyLong())).thenAnswer(invocation -> {
            ChatMessage anchor = new ChatMessage();
            anchor.setId(invocation.getArgument(0));
            anchor.setUserId(invocation.getArgument(1));
            return anchor;
        });
        service = new ChatService(mapper, llm, consent, EncryptionKeys.forTests(KEY),
                new TransactionTemplate(transactionManager));
    }

    @Test
    void llmContextUsesRecentTwentyInChronologicalOrder() {
        when(mapper.insert(any(ChatMessage.class))).thenAnswer(inv -> {
            inv.<ChatMessage>getArgument(0).setId(61L);
            return 1;
        });
        List<ChatMessage> newestFirst = new ArrayList<>();
        for (long id = 60; id >= 41; id--) newestFirst.add(message(id, "消息" + id));
        when(mapper.selectList(any())).thenReturn(newestFirst);
        when(llm.empathyReply(anyLong(), anyString(), anyList())).thenAnswer(inv -> {
            List<LlmService.ChatMessage> history = inv.getArgument(2);
            assertEquals(20, history.size());
            assertEquals("消息41", history.get(0).getContent());
            assertEquals("消息60", history.get(19).getContent());
            return "回复";
        });

        service.send(7L, "当前消息");

        ArgumentCaptor<LambdaQueryWrapper<ChatMessage>> query = queryCaptor();
        verify(mapper).selectList(query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("ORDER BY id DESC LIMIT 20"));
        assertTrue(query.getValue().getSqlSegment().contains("id <"));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue(61L));
        verify(consent).requireAgreed(7L);
    }

    @Test
    void historyReturnsNewestPageInChronologicalOrderAndDecrypts() {
        when(mapper.selectList(any())).thenReturn(List.of(message(30, "新"), message(29, "旧")));

        List<ChatMessage> result = service.history(7L, 1, 2);

        assertEquals(List.of(29L, 30L), result.stream().map(ChatMessage::getId).toList());
        assertEquals("旧", result.get(0).getContent());
        ArgumentCaptor<LambdaQueryWrapper<ChatMessage>> query = queryCaptor();
        verify(mapper).selectList(query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("ORDER BY id DESC LIMIT 2 OFFSET 0"));
    }

    @Test
    void cursorLoadsOlderMessagesWithoutOffsetEvenWhenNewMessagesArrive() {
        when(mapper.selectList(any())).thenReturn(List.of(message(28, "较近"), message(27, "较早")));

        List<ChatMessage> result = service.history(7L, 2, 2, 29L);

        assertEquals(List.of(27L, 28L), result.stream().map(ChatMessage::getId).toList());
        ArgumentCaptor<LambdaQueryWrapper<ChatMessage>> query = queryCaptor();
        verify(mapper).selectList(query.capture());
        String sql = query.getValue().getSqlSegment();
        assertTrue(sql.contains("id <"));
        assertTrue(sql.contains("ORDER BY id DESC LIMIT 2"));
        assertFalse(sql.contains("OFFSET"));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue(29L));
    }

    @Test
    void withdrawnConsentStopsSendBeforePersistenceOrLlmCall() {
        doThrow(new BizException(ResultCode.CONSENT_REQUIRED)).when(consent).requireAgreed(7L);
        assertThrows(BizException.class, () -> service.send(7L, "不能继续处理的内容"));
        verifyNoInteractions(mapper, llm);
    }

    @Test
    void withdrawnConsentStopsHistoryRead() {
        doThrow(new BizException(ResultCode.CONSENT_REQUIRED)).when(consent).requireAgreed(7L);
        assertThrows(BizException.class, () -> service.history(7L, 1, 20));
        verifyNoInteractions(mapper, llm);
    }

    @Test
    void historyDeletionRemainsAvailableAfterWithdrawal() {
        service.clearHistory(7L);
        verify(mapper).delete(any(LambdaQueryWrapper.class));
        verifyNoInteractions(consent, llm);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<LambdaQueryWrapper<ChatMessage>> queryCaptor() {
        return ArgumentCaptor.forClass((Class) LambdaQueryWrapper.class);
    }

    private ChatMessage message(long id, String text) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setUserId(7L);
        message.setRole(id % 2 == 0 ? "ASSISTANT" : "USER");
        message.setContent(EncryptionUtil.encrypt(text, EncryptionUtil.deriveKey(KEY)));
        return message;
    }
}
