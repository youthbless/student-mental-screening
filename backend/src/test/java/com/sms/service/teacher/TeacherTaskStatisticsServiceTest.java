package com.sms.service.teacher;

import com.sms.service.shared.RiskEngine;
import com.sms.common.BizException;
import com.sms.mapper.TeacherTaskStatisticsMapper;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import com.sms.vo.TeacherTaskStatisticsVO;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TeacherTaskStatisticsServiceTest {
    TeacherTaskStatisticsMapper mapper=mock(TeacherTaskStatisticsMapper.class);
    TeacherTaskStatisticsService service=new TeacherTaskStatisticsService(mapper,new TeacherDataScope());
    Map<String,Object> counts() {
        Map<String,Object> row=new HashMap<>();
        for(String key:("visible not_started in_progress completed classifiable unknown_completed focus_below focus_depression focus_anxiety focus_both "
                +"phq9_none phq9_mild phq9_moderate phq9_moderately_severe phq9_severe gad7_none gad7_mild gad7_moderate gad7_severe "
                +"unknown_legacy unknown_unsupported unknown_missing unknown_invalid safety_flagged safety_not_triggered safety_unknown pending_records pending_students").split(" ")) row.put(key,BigDecimal.ZERO);
        return row;
    }
    @BeforeEach void login(){UserContext.set(new CurrentUser(2L,"teacher","COUNSELOR","教师",0L));}
    @AfterEach void clear(){UserContext.clear();}
    @Test void bindsTeacherAndVersionAndKeepsCountsDistinct() {
        var meta=new TeacherTaskStatisticsVO();meta.setTaskId(8L);meta.setPublishedCount(30L);
        var row=counts();row.put("visible",new BigDecimal(12));row.put("completed",new BigDecimal(8));
        row.put("classifiable",new BigDecimal(6));row.put("unknown_completed",new BigDecimal(2));
        row.put("focus_both",new BigDecimal(3));row.put("pending_records",new BigDecimal(5));row.put("pending_students",new BigDecimal(4));
        when(mapper.metadata(8L,2L)).thenReturn(meta);when(mapper.aggregate(8L,2L,RiskEngine.VERSION)).thenReturn(row);
        var result=service.statistics(8L);
        assertEquals(30,result.getPublishedCount());assertEquals(12,result.getVisibleCount());
        assertEquals(5,result.getPendingRecordCount());assertEquals(4,result.getPendingStudentCount());
        assertEquals(3,result.getFocusCounts().get("BOTH"));assertEquals(2,result.getUnknownCompletedCount());
        assertEquals(RiskEngine.VERSION,result.getRuleVersion());assertNotNull(result.getGeneratedAt());
    }
    @Test void emptyVisibleScopeReturnsActualZerosAndAllBuckets() {
        when(mapper.metadata(8L,2L)).thenReturn(new TeacherTaskStatisticsVO());when(mapper.aggregate(8L,2L,RiskEngine.VERSION)).thenReturn(counts());
        var result=service.statistics(8L);
        assertEquals(0,result.getVisibleCount());assertEquals(4,result.getFocusCounts().size());
        assertEquals(5,result.getPhq9SeverityCounts().size());assertEquals(4,result.getGad7SeverityCounts().size());
        assertEquals(3,result.getSafetyCounts().size());assertTrue(result.getSafetyCounts().values().stream().allMatch(it->it==0));
    }
    @Test void foreignOrMissingTaskNeverReachesAggregate() {
        assertEquals(404,assertThrows(BizException.class,()->service.statistics(8L)).getCode());
        verify(mapper,never()).aggregate(any(),any(),any());
    }
    @Test void invalidIdRejectedBeforeQuery() {
        for(Long id:new Long[]{null,0L,-1L})assertEquals(400,assertThrows(BizException.class,()->service.statistics(id)).getCode());
        verifyNoInteractions(mapper);
    }
    @Test void wrongRoleAndAnonymousCannotReadStatistics() {
        for(String role:List.of("STUDENT","ADMIN")) {
            UserContext.set(new CurrentUser(1L,"other",role,"其他",0L));
            assertEquals(403,assertThrows(BizException.class,()->service.statistics(8L)).getCode());
        }
        UserContext.clear();assertEquals(401,assertThrows(BizException.class,()->service.statistics(8L)).getCode());
        verifyNoInteractions(mapper);
    }
}
