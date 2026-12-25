package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.sms.service.shared.RiskEngine;
import com.sms.service.shared.ScreeningTaskService;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.dto.ScaleSubmitRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.service.llm.FallbackTemplates;
import com.sms.service.llm.AnalysisResult;
import com.sms.service.llm.LlmService;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.vo.AssessmentVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScaleServiceTest {
    private static final String BATCH = "123e4567-e89b-42d3-a456-426614174000";
    private static final String KEY = "scale-unit-test-encryption-key-32b!!";
    private ScaleRecordMapper scales;
    private AssessmentMapper assessments;
    private RiskRecordMapper risks;
    private UserMapper users;
    private ConsentService consent;
    private LlmService llm;
    private ScaleService service;
    private ScreeningTaskService tasks;
    private ScreeningIntakeService intakes;

    @BeforeAll
    static void initTables() {
        for (Class<?> type : List.of(ScaleRecord.class, User.class, RiskRecord.class, Assessment.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), type);
        }
    }

    /** 单测不启 Spring 事务：透传执行 callback，隔离级别由 Service 构造时设置、不影响本测试。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static TransactionTemplate passthroughTransactionTemplate() {
        return new TransactionTemplate(mock(org.springframework.transaction.PlatformTransactionManager.class)) {
            @Override
            public Object execute(TransactionCallback action) {
                return action.doInTransaction(null);
            }
        };
    }

    @BeforeEach
    void setUp() {
        scales = mock(ScaleRecordMapper.class);
        doCallRealMethod().when(scales).selectBatchRecords(any(), any());
        assessments = mock(AssessmentMapper.class);
        risks = mock(RiskRecordMapper.class);
        users = mock(UserMapper.class);
        consent = mock(ConsentService.class);
        llm = mock(LlmService.class);
        tasks = mock(ScreeningTaskService.class);
        intakes = mock(ScreeningIntakeService.class);
        var intake=new ScreeningIntake(); intake.setTaskId(42L); intake.setUserId(7L); intake.setBatchId(BATCH);
        intake.setDuration("NOT_PROVIDED"); intake.setImpact("NOT_PROVIDED"); intake.setHelpSeeking("NOT_PROVIDED");
        lenient().when(intakes.requireSaved(7L,BATCH)).thenReturn(intake);
        service = new ScaleService(scales, assessments, risks, consent,
                new RiskEngine(), llm, new StudentDataScope(users), tasks, intakes, passthroughTransactionTemplate(),
                EncryptionKeys.forTests(KEY));
        User student = new User(); student.setRole("STUDENT");
        lenient().when(users.selectForUpdate(7L)).thenReturn(student);
        lenient().when(scales.selectList(any())).thenReturn(List.of());
        lenient().when(scales.insert(any(ScaleRecord.class))).thenAnswer(inv -> {
            inv.<ScaleRecord>getArgument(0).setId(101L);
            return 1;
        });
        lenient().when(assessments.insert(any(Assessment.class))).thenAnswer(inv -> {
            inv.<Assessment>getArgument(0).setId(201L);
            return 1;
        });
        lenient().when(llm.analyze(anyString(), anyInt(), anyString()))
                .thenAnswer(inv -> FallbackTemplates.analyzeFallback(inv.getArgument(0), inv.getArgument(1)));
    }

    @Test
    void failedAiUpdateReturnsTheAlreadySavedFallbackReport() {
        AnalysisResult generated = new AnalysisResult();
        generated.setSummary("模型摘要");
        generated.setSuggestion("模型建议");
        when(llm.analyze(anyString(), anyInt(), anyString())).thenReturn(generated);
        when(assessments.update(any())).thenThrow(new DataAccessResourceFailureException("database unavailable"));

        AssessmentVO result = service.submit(7L, request("PHQ9", Collections.nCopies(9, 0)));

        var fallback = FallbackTemplates.analyzeFallback("PHQ-9", 0);
        assertEquals(fallback.getSummary(), result.getAiSummary());
        assertEquals(fallback.getSuggestion(), result.getAiSuggestion());
        verify(scales).insert(any(ScaleRecord.class));
        verify(assessments).insert(any(Assessment.class));
    }

    @Test
    void firstScaleDoesNotMergeAnyHistoricalResult() {
        AssessmentVO result = service.submit(7L, request("PHQ9", Collections.nCopies(9, 0)));
        assertNull(result.getRiskLevel());
        assertFalse(result.getReviewRequired());
        assertEquals(RiskEngine.VERSION,result.getRuleVersion());
        assertFalse(result.isBatchComplete());
        assertEquals(1, result.getSources().size());
        assertEquals(BATCH, result.getBatchId());
        ArgumentCaptor<LambdaQueryWrapper<ScaleRecord>> query = queryCaptor();
        verify(scales).selectList(query.capture());
        String sql = query.getValue().getSqlSegment();
        assertTrue(sql.contains("batch_id ="));
        assertTrue(sql.contains("user_id ="));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue(BATCH));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue(7L));
        verify(scales, never()).selectOne(any());
        verifyNoInteractions(risks);
    }

    @Test
    void companionScoreContributesOnlyWithinSelectedBatchAndIsSnapshotted() {
        ScaleRecord other = record(99L, "GAD7", List.of(3, 3, 3, 3, 3, 0, 0));
        when(scales.selectList(any())).thenReturn(List.of(other));
        AssessmentVO result = service.submit(7L, request("PHQ9", Collections.nCopies(9, 0)));
        assertTrue(result.getReviewRequired());
        assertTrue(result.isBatchComplete());
        assertEquals(2, result.getSources().size());
        assertTrue(result.getRiskReason().contains("总分 15"));
        ArgumentCaptor<Assessment> saved = ArgumentCaptor.forClass(Assessment.class);
        verify(assessments).insert(saved.capture());
        assertEquals(99L, saved.getValue().getOtherScaleRecordId());
        assertEquals(result.getRiskReason(), saved.getValue().getRiskReason());
        ArgumentCaptor<RiskRecord> risk = ArgumentCaptor.forClass(RiskRecord.class);
        verify(risks).insert(risk.capture());
        assertEquals("REVIEW",risk.getValue().getLevel());
        assertEquals(BATCH,risk.getValue().getBatchId());
        assertFalse(risk.getValue().getReason().contains("持续"));
    }

    @Test
    void lowTotalWithCurrentCrisisItemUsesFixedHelpInsteadOfLlm() {
        AssessmentVO result = service.submit(7L, request("PHQ9", List.of(0, 0, 0, 0, 0, 0, 0, 0, 2)));
        assertTrue(result.getReviewRequired());
        assertEquals(2, result.getTotalScore());
        assertTrue(result.getAiSummary().contains("自伤"));
        assertFalse(result.getAiSummary().contains("平稳"));
        assertTrue(result.getAiSuggestion().contains("立即"));
        verifyNoInteractions(llm);
    }

    @Test
    void crisisItemInCompanionPhqOverridesLowGadSummary() {
        when(scales.selectList(any())).thenReturn(List.of(record(99L, "PHQ9", List.of(0, 0, 0, 0, 0, 0, 0, 0, 2))));
        AssessmentVO result = service.submit(7L, request("GAD7", Collections.nCopies(7, 0)));
        assertTrue(result.getReviewRequired());
        assertTrue(result.isBatchComplete());
        assertTrue(result.getRiskReason().contains("第 9 题"));
        assertTrue(result.getAiSummary().contains("自伤"));
        assertFalse(result.getAiSummary().contains("平稳"));
        verifyNoInteractions(llm);
    }

    @Test
    void answersAndAiTextAreEncryptedForTheStudentAndLegacyCiphertextStillScores() {
        EncryptionKeys keys = EncryptionKeys.forTests(KEY);
        ScaleRecord other = record(99L, "GAD7", List.of(3, 3, 3, 3, 3, 0, 0));
        String plainOther = other.getAnswers();
        other.setAnswers(keys.encryptForUser(plainOther, 7L));
        when(scales.selectList(any())).thenReturn(List.of(other));
        when(scales.insert(any(ScaleRecord.class))).thenAnswer(inv -> {
            ScaleRecord row = inv.getArgument(0);
            assertTrue(row.getAnswers().startsWith("v1:"));
            assertFalse(row.getAnswers().contains("[0"));
            assertEquals(JSONUtil.toJsonStr(Collections.nCopies(9, 0)), keys.decryptForUser(row.getAnswers(), 7L));
            assertThrows(EncryptionUtil.DecryptionException.class, () -> keys.decryptForUser(row.getAnswers(), 8L));
            row.setId(101L);
            return 1;
        });
        when(assessments.insert(any(Assessment.class))).thenAnswer(inv -> {
            Assessment row = inv.getArgument(0);
            assertTrue(row.getAiSummary().startsWith("v1:"));
            assertTrue(row.getAiSuggestion().startsWith("v1:"));
            assertFalse(row.getAiSummary().contains("筛查"));
            row.setId(201L);
            return 1;
        });

        AssessmentVO result = service.submit(7L, request("PHQ9", Collections.nCopies(9, 0)));

        assertTrue(result.getReviewRequired());
        assertTrue(result.getRiskReason().contains("总分 15"));
        assertTrue(result.getAiSummary().contains("筛查"));
        assertFalse(result.getAiSummary().startsWith("v1:"));
    }

    @Test
    void duplicateScaleInBatchCannotCreateAnotherReport() {
        when(scales.selectList(any())).thenReturn(List.of(record(99L, "PHQ9", Collections.nCopies(9, 0))));
        assertThrows(BizException.class, () -> service.submit(7L, request("PHQ9", Collections.nCopies(9, 0))));
        verify(scales, never()).insert(any(ScaleRecord.class));
        verifyNoInteractions(assessments, risks, llm);
    }

    @Test
    void databaseUniqueConstraintAlsoRejectsDuplicateSubmission() {
        when(scales.insert(any(ScaleRecord.class))).thenThrow(new DuplicateKeyException("duplicate"));
        BizException failure = assertThrows(BizException.class,
                () -> service.submit(7L, request("PHQ9", Collections.nCopies(9, 0))));
        assertTrue(failure.getMessage().contains("重复提交"));
        assertEquals(400, failure.getCode());
        verifyNoInteractions(assessments, risks, llm);
    }

    @Test
    void withdrawnConsentRejectsBeforeAnyDataQuery() {
        doThrow(new BizException(ResultCode.CONSENT_REQUIRED)).when(consent).requireAgreed(7L);
        assertThrows(BizException.class, () -> service.submit(7L, request("PHQ9", Collections.nCopies(9, 0))));
        verifyNoInteractions(scales, users, assessments, risks, llm);
    }

    @Test
    void missingBatchRejectsBeforePersistence() {
        var req = request("PHQ9", Collections.nCopies(9, 0));
        req.setBatchId(null);
        assertEquals(400, assertThrows(BizException.class, () -> service.submit(7L, req)).getCode());
        verifyNoInteractions(scales, users, assessments, risks, llm);
    }

    @Test
    void invalidBatchRejectsBeforePersistence() {
        ScaleSubmitRequest req = request("PHQ9", Collections.nCopies(9, 0));
        req.setBatchId("old-latest-result");
        assertThrows(BizException.class, () -> service.submit(7L, req));
        verifyNoInteractions(scales, users, assessments, risks, llm);
    }

    @Test
    void uppercaseUuidIsNormalizedToPreventAlternateBatchSpellings() {
        ScaleSubmitRequest req = request("PHQ9", Collections.nCopies(9, 0));
        req.setBatchId(BATCH.toUpperCase());
        assertEquals(BATCH, service.submit(7L, req).getBatchId());
    }

    @Test
    void missingAnswersAreRejectedAsBusinessValidation() {
        assertThrows(BizException.class, () -> service.submit(7L, request("PHQ9", null)));
        verifyNoInteractions(scales, users, assessments, risks, llm);
    }

    @Test
    void arbitraryOrExpiredBatchCannotReachAnswerPersistence() {
        doThrow(new BizException(404,"not assigned")).when(tasks).requireOpen(7L,BATCH);
        assertEquals(404, assertThrows(BizException.class,
                () -> service.submit(7L,request("PHQ9",Collections.nCopies(9,0)))).getCode());
        verify(users).selectForUpdate(7L);
        verifyNoInteractions(scales, assessments, risks, llm);
    }

    @Test
    void gadOnlyReportHasNoSafetyResult() {
        AssessmentVO report = service.submit(7L, request("GAD7", Collections.nCopies(7, 0)));
        assertNull(report.getSafetyConcern());
    }

    @Test
    void sameBatchPendingIsRefreshedWithLatestReportAndIndependentSafety() {
        RiskRecord pending = new RiskRecord();
        pending.setId(8L);
        pending.setReviewVersion(4L);
        pending.setLevel("REVIEW");
        when(risks.selectOne(any())).thenReturn(pending);
        AssessmentVO result = service.submit(7L, request("PHQ9", List.of(0, 0, 0, 0, 0, 0, 0, 0, 2)));
        verify(risks).updateById(pending);
        assertEquals(5L,pending.getReviewVersion());
        verify(risks, never()).insert(any(RiskRecord.class));
        assertEquals("SAFETY", pending.getLevel());
        assertEquals(result.getId(), pending.getAssessmentId());
        assertTrue(result.getSafetyConcern());
        ArgumentCaptor<LambdaQueryWrapper<RiskRecord>> query=ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(risks).selectOne(query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("batch_id"));
        assertTrue(query.getValue().getParamNameValuePairs().containsValue(BATCH));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<LambdaQueryWrapper<ScaleRecord>> queryCaptor() {
        return ArgumentCaptor.forClass((Class) LambdaQueryWrapper.class);
    }

    private ScaleSubmitRequest request(String type, List<Integer> answers) {
        ScaleSubmitRequest request = new ScaleSubmitRequest();
        request.setBatchId(BATCH);
        request.setScaleType(type);
        request.setAnswers(answers);
        return request;
    }

    private ScaleRecord record(long id, String type, List<Integer> answers) {
        ScaleRecord record = new ScaleRecord();
        record.setId(id);
        record.setUserId(7L);
        record.setBatchId(BATCH);
        record.setScaleType(type);
        record.setAnswers(JSONUtil.toJsonStr(answers));
        record.setTotalScore(answers.stream().mapToInt(Integer::intValue).sum());
        record.setCreatedAt(LocalDateTime.now());
        return record;
    }
}
