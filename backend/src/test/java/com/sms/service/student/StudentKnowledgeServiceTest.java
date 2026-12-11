package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.security.RateLimiter;
import com.sms.mapper.KnowledgeArticleMapper;
import com.sms.service.llm.LlmService;
import com.sms.vo.KnowledgeAnswerVO;
import com.sms.vo.KnowledgeEntryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentKnowledgeServiceTest {

    @Mock
    private KnowledgeArticleMapper articles;

    @Mock
    private LlmService llm;

    @Mock
    private ConsentService consent;

    private StudentKnowledgeService service;
    private KnowledgeEntryVO anxiety;
    private KnowledgeEntryVO brief;

    @BeforeEach
    void setUp() {
        service = new StudentKnowledgeService(articles, llm, consent, new KnowledgeRetriever());
        anxiety = entry(1L, "焦虑与普通紧张的区别", "焦虑",
                "反复担心、紧张不安", "专业评估会了解持续时间、生活影响和功能变化", "适用于高校学生了解一般知识");
        brief = entry(2L, "焦虑的常见表现", "焦虑", "担心和紧张", "评估日常功能", "一般心理知识");
        lenient().when(articles.selectPublic(isNull(), eq(200))).thenReturn(List.of(anxiety, brief));
        lenient().when(llm.knowledgeAnswer(anyString(), anyList()))
                .thenReturn(new LlmService.KnowledgeReply("模型回答", List.of(1L), false));
    }

    @Test
    void modelAnswerOnlyReturnsSourcesCitedFromThisRetrieval() {
        KnowledgeAnswerVO result = service.ask(7L, "焦虑和普通紧张有什么区别");

        assertEquals("模型回答", result.getAnswer());
        assertEquals(1, result.getSources().size());
        assertEquals(1L, result.getSources().get(0).getArticleId());
        assertFalse(result.isCrisis());
        assertFalse(result.isInsufficient());
        assertFalse(result.isDegraded());
        verify(consent).requireAgreed(7L);
        verify(llm).knowledgeAnswer(eq("焦虑和普通紧张有什么区别"), anyList());
    }

    @Test
    void citationOutsideRetrievalFallsBackToOriginalEntries() {
        when(llm.knowledgeAnswer(anyString(), anyList()))
                .thenReturn(new LlmService.KnowledgeReply("无效引用", List.of(999L), false));

        KnowledgeAnswerVO result = service.ask(7L, "焦虑和普通紧张有什么区别");

        assertTrue(result.isDegraded());
        assertEquals(2, result.getSources().size());
        assertTrue(result.getAnswer().startsWith("以下为已审核知识资料原文"));
    }

    @Test
    void modelFailureFallsBackToOriginalEntries() {
        when(llm.knowledgeAnswer(anyString(), anyList())).thenThrow(new IllegalStateException("down"));

        KnowledgeAnswerVO result = service.ask(7L, "焦虑和普通紧张有什么区别");

        assertTrue(result.isDegraded());
        assertEquals(2, result.getSources().size());
        assertFalse(result.isInsufficient());
    }

    @Test
    void fallbackReplyIsExposedAsDegradedOriginalContent() {
        when(llm.knowledgeAnswer(anyString(), anyList()))
                .thenReturn(new LlmService.KnowledgeReply("原文回退", List.of(1L, 2L), true));

        KnowledgeAnswerVO result = service.ask(7L, "焦虑和普通紧张有什么区别");

        assertTrue(result.isDegraded());
        assertEquals("原文回退", result.getAnswer());
        assertEquals(2, result.getSources().size());
    }

    @Test
    void crisisQuestionUsesFixedHelpWithoutRetrievalOrModel() {
        KnowledgeAnswerVO result = service.ask(7L, "我不想活了");

        assertTrue(result.isCrisis());
        assertTrue(result.getSources().isEmpty());
        assertTrue(result.getAnswer().contains("12356"));
        assertFalse(result.isDegraded());
        verifyNoInteractions(articles, llm);
    }

    @Test
    void chatQuotaDoesNotConsumeKnowledgeQuotaAndCrisisSurvivesKnowledgeLimit() {
        long userId = 937621L;
        for (int i = 0; i < 20; i++) assertTrue(RateLimiter.tryAcquire(userId));
        for (int i = 0; i < 20; i++) assertNotNull(service.ask(userId, "校园卡怎么办理"));
        assertEquals(ResultCode.RATE_LIMITED.getCode(),
                assertThrows(BizException.class, () -> service.ask(userId, "校园卡怎么办理")).getCode());
        assertTrue(service.ask(userId, "我不想活了").isCrisis());
        verifyNoInteractions(llm);
    }

    @Test
    void noMatchingKnowledgeReturnsInsufficientWithoutModel() {
        KnowledgeAnswerVO result = service.ask(7L, "校园卡怎么办理");

        assertTrue(result.isInsufficient());
        assertTrue(result.getSources().isEmpty());
        assertFalse(result.isCrisis());
        verifyNoInteractions(llm);
    }

    @Test
    void withdrawnConsentStopsAskBeforeRetrieval() {
        doThrow(new BizException(ResultCode.CONSENT_REQUIRED)).when(consent).requireAgreed(7L);

        BizException error = assertThrows(BizException.class, () -> service.ask(7L, "焦虑怎么办"));

        assertEquals(ResultCode.CONSENT_REQUIRED.getCode(), error.getCode());
        verifyNoInteractions(articles, llm);
    }

    @Test
    void searchEscapesLikeWildcardsAndValidatesBounds() {
        when(articles.selectPublic("%100\\%\\_%", 5)).thenReturn(List.of(anxiety));

        assertEquals(1, service.search("100%_", 5).size());
        verify(articles).selectPublic("%100\\%\\_%", 5);
        assertThrows(BizException.class, () -> service.search("关键词", 0));
        assertThrows(BizException.class, () -> service.search("关键词", 51));
        assertThrows(BizException.class, () -> service.search("字".repeat(81), 10));
    }

    @Test
    void blankSearchKeywordBrowsesCurrentEntries() {
        when(articles.selectPublic(isNull(), eq(10))).thenReturn(List.of(anxiety));

        assertEquals(1, service.search("  ", 10).size());
        verify(articles).selectPublic(isNull(), eq(10));
    }

    private KnowledgeEntryVO entry(Long id, String title, String category, String manifestations,
                                   String guide, String applicability) {
        KnowledgeEntryVO entry = new KnowledgeEntryVO();
        entry.setArticleId(id);
        entry.setVersion(1);
        entry.setTitle(title);
        entry.setCategory(category);
        entry.setManifestations(manifestations);
        entry.setAssessmentGuide(guide);
        entry.setApplicability(applicability);
        entry.setSourceName("虚构来源");
        entry.setSourceUrl("https://example.org/source");
        entry.setReviewerName("虚构审核人");
        return entry;
    }
}
