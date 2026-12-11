package com.sms.service.teacher;

import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.RiskRecordMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private AssessmentMapper assessmentMapper;
    @Mock
    private ScaleRecordMapper scaleRecordMapper;
    @Mock
    private RiskRecordMapper riskRecordMapper;
    @Mock
    private UserMapper userMapper;
    @Mock
    private TeacherDataScope scope;

    private DashboardService service() {
        when(scope.teacherId()).thenReturn(7L);
        when(scope.students(any(), anyString(), eq(7L))).thenAnswer(invocation -> invocation.getArgument(0));
        return new DashboardService(assessmentMapper, scaleRecordMapper, riskRecordMapper, userMapper, scope);
    }

    @Test
    @SuppressWarnings("unchecked")
    void trendFillsSevenDaysWithZeroCounts() {
        Map<String, Object> today = new HashMap<>();
        today.put("date", LocalDate.now().toString());
        today.put("cnt", 3L);
        Map<String, Object> threeDaysAgo = new HashMap<>();
        threeDaysAgo.put("date", LocalDate.now().minusDays(3).toString());
        threeDaysAgo.put("cnt", 1L);
        when(assessmentMapper.selectMaps(any())).thenReturn(List.of(today, threeDaysAgo));

        List<Map<String, Object>> trend = (List<Map<String, Object>>) service().overview().get("trend");

        assertEquals(7, trend.size());
        assertEquals(LocalDate.now().minusDays(6).toString(), trend.get(0).get("date"));
        assertEquals(LocalDate.now().toString(), trend.get(6).get("date"));
        assertEquals(List.of(0L, 0L, 0L, 1L, 0L, 0L, 3L),
                trend.stream().map(day -> day.get("count")).toList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void trendReportsRealZerosWhenThereIsNoRecord() {
        when(assessmentMapper.selectMaps(any())).thenReturn(List.of());

        List<Map<String, Object>> trend = (List<Map<String, Object>>) service().overview().get("trend");

        assertEquals(7, trend.size());
        assertTrue(trend.stream().allMatch(day -> Long.valueOf(0L).equals(day.get("count"))));
    }
}
