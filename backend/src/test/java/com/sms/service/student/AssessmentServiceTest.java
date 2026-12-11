package com.sms.service.student;

import com.sms.common.BizException;
import com.sms.entity.Assessment;
import com.sms.entity.ScaleRecord;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.utils.EncryptionKeys;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AssessmentServiceTest {
    private final EncryptionKeys keys = EncryptionKeys.forTests("assessment-unit-test-key-32bytes");

    @Test
    void firstReportDoesNotAcquireCompanionFromALaterSubmission() {
        AssessmentMapper assessments = mock(AssessmentMapper.class);
        ScaleRecordMapper scales = mock(ScaleRecordMapper.class);
        Assessment assessment = assessment(null);
        when(assessments.selectById(1L)).thenReturn(assessment);
        when(scales.selectById(11L)).thenReturn(record(11L, "PHQ9"));
        var result = new AssessmentService(assessments, scales, keys).get(7L, 1L);
        assertFalse(result.isBatchComplete());
        assertEquals(1, result.getSources().size());
        verify(scales, never()).selectList(any());
    }

    @Test
    void combinedReportReadsExactlyItsSnapshottedRecordIds() {
        AssessmentMapper assessments = mock(AssessmentMapper.class);
        ScaleRecordMapper scales = mock(ScaleRecordMapper.class);
        when(assessments.selectById(1L)).thenReturn(assessment(12L));
        when(scales.selectById(11L)).thenReturn(record(11L, "PHQ9"));
        when(scales.selectById(12L)).thenReturn(record(12L, "GAD7"));
        var result = new AssessmentService(assessments, scales, keys).get(7L, 1L);
        assertTrue(result.isBatchComplete());
        assertEquals(2, result.getSources().size());
        assertEquals("保存时的依据", result.getRiskReason());
        verify(scales, never()).selectList(any());
    }

    @Test
    void anotherUserCannotReadReportOrItsSourceRecords() {
        AssessmentMapper assessments = mock(AssessmentMapper.class);
        ScaleRecordMapper scales = mock(ScaleRecordMapper.class);
        when(assessments.selectById(1L)).thenReturn(assessment(12L));
        assertThrows(BizException.class, () -> new AssessmentService(assessments, scales, keys).get(8L, 1L));
        verifyNoInteractions(scales);
    }

    @Test
    void paginationRejectsUnboundedSizeAndInvalidPage() {
        AssessmentMapper assessments = mock(AssessmentMapper.class);
        ScaleRecordMapper scales = mock(ScaleRecordMapper.class);
        AssessmentService service = new AssessmentService(assessments, scales, keys);
        assertThrows(BizException.class, () -> service.list(7L, 0, 10));
        assertThrows(BizException.class, () -> service.list(7L, 1, 100000));
        verifyNoInteractions(assessments, scales);
    }

    @Test
    void encryptedSummaryDecryptsForOwnerAndLegacyPlaintextSuggestionStillReads() {
        AssessmentMapper assessments = mock(AssessmentMapper.class);
        ScaleRecordMapper scales = mock(ScaleRecordMapper.class);
        Assessment assessment = assessment(null);
        assessment.setAiSummary(keys.encryptForUser("模型摘要", 7L));
        assessment.setAiSuggestion("旧的明文建议");
        when(assessments.selectById(1L)).thenReturn(assessment);
        when(scales.selectById(11L)).thenReturn(record(11L, "PHQ9"));

        var result = new AssessmentService(assessments, scales, keys).get(7L, 1L);

        assertEquals("模型摘要", result.getAiSummary());
        assertEquals("旧的明文建议", result.getAiSuggestion());
        assertFalse(result.getAiSummary().startsWith("v1:"));
    }

    private Assessment assessment(Long otherId) {
        Assessment assessment = new Assessment();
        assessment.setId(1L);
        assessment.setUserId(7L);
        assessment.setScaleRecordId(11L);
        assessment.setOtherScaleRecordId(otherId);
        assessment.setRiskReason("保存时的依据");
        assessment.setRiskLevel("GREEN");
        return assessment;
    }

    private ScaleRecord record(long id, String type) {
        ScaleRecord record = new ScaleRecord();
        record.setId(id);
        record.setUserId(7L);
        record.setScaleType(type);
        record.setBatchId("123e4567-e89b-42d3-a456-426614174000");
        return record;
    }
}
