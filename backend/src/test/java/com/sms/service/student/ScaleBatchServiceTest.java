package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.sms.service.shared.ScreeningTaskService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.common.BizException;
import com.sms.entity.Assessment;
import com.sms.entity.ScaleRecord;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.ScaleRecordMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ScaleBatchServiceTest {
    private static final String BATCH = "123e4567-e89b-42d3-a456-426614174000";
    private ScaleRecordMapper scales;
    private AssessmentMapper assessments;
    private ScreeningTaskService tasks;
    private ScaleBatchService service;

    @BeforeAll
    static void initTables() {
        for (Class<?> type : List.of(ScaleRecord.class, Assessment.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), type);
        }
    }

    @BeforeEach
    void setUp() {
        scales = mock(ScaleRecordMapper.class);
        doCallRealMethod().when(scales).selectBatchRecords(any(), any());
        assessments = mock(AssessmentMapper.class);
        tasks = mock(ScreeningTaskService.class);
        service = new ScaleBatchService(scales, assessments, mock(ConsentService.class), tasks);
    }

    @Test
    void batchReadRequiresPublishedAssignment() {
        doThrow(new BizException(404, "not assigned")).when(tasks).requireAssigned(7L, BATCH);
        assertThrows(BizException.class, () -> service.batch(7L, BATCH));
        verifyNoInteractions(scales);
    }

    @Test
    void batchRecoveryReturnsSavedReportAndItsSafetyConcern() {
        var record = new ScaleRecord();
        record.setId(101L);
        record.setScaleType("PHQ9");
        var saved = new Assessment();
        saved.setId(201L);
        saved.setSafetyConcern(true);
        when(scales.selectList(any())).thenReturn(List.of(record));
        when(assessments.selectOne(any())).thenReturn(saved);

        var batch = service.batch(7L, BATCH);

        assertFalse(batch.isComplete());
        assertEquals(201L, batch.getAssessmentId());
        assertTrue(batch.getSafetyConcern());
    }

    @Test
    void malformedBatchIdIsRejectedBeforeAnyQuery() {
        assertEquals(400, assertThrows(BizException.class, () -> service.batch(7L, "not-a-uuid")).getCode());
        verifyNoInteractions(scales, assessments, tasks);
    }
}
