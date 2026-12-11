package com.sms.service.teacher;

import com.sms.service.shared.AuditLogWriter;
import com.sms.common.BizException;
import com.sms.dto.ReviewRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import com.sms.vo.RiskRecordVO;
import com.sms.mapper.projection.RiskEvidenceRow;
import org.junit.jupiter.api.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TeacherRiskAccessTest {
    RiskRecordMapper risks = mock(RiskRecordMapper.class);
    UserMapper users = mock(UserMapper.class);
    SchoolClassMapper classes = mock(SchoolClassMapper.class);
    ClassStudentMapper students = mock(ClassStudentMapper.class);
    AuditLogMapper logs = mock(AuditLogMapper.class);
    TeacherDataScope scope = new TeacherDataScope();
    RiskRecordService service = new RiskRecordService(risks, users, classes, students, new AuditLogWriter(logs), scope);

    @BeforeEach void setup() {
        UserContext.set(new CurrentUser(2L, "teacher", "COUNSELOR", "教师", 0L));
        RiskRecord risk = new RiskRecord(); risk.setId(20L); risk.setUserId(4L);
        when(risks.selectOne(any())).thenReturn(risk);
        User student = new User(); student.setId(4L); student.setRole("STUDENT");
        when(users.selectForUpdate(4L)).thenReturn(student);
        ClassStudent membership = new ClassStudent(); membership.setStudentId(4L); membership.setClassId(10L);
        when(students.selectForUpdate(4L)).thenReturn(membership);
        SchoolClass group = new SchoolClass(); group.setId(10L); group.setTeacherId(2L);
        when(classes.selectForUpdate(10L)).thenReturn(group);
        when(risks.reviewForTeacher(anyLong(), anyLong(), anyLong(), anyString(),anyString(),anyString(),any())).thenReturn(1);
    }
    static ReviewRequest request(String remark) {
        var req=new ReviewRequest();req.setExpectedVersion(3L);req.setReviewSuggestion("CAMPUS_ASSESSMENT");
        req.setReviewRemark(remark);return req;
    }
    @AfterEach void cleanup() { UserContext.clear(); }

    @Test void listUsesCurrentTeacherAndMasksNames() {
        var row = new RiskEvidenceRow(); row.setRealName("学生甲"); row.setReviewerName("教师甲");
        when(risks.selectTeacherList(2L, "PENDING")).thenReturn(List.of(row));
        var result = service.list("PENDING");
        assertNotEquals("学生甲", result.get(0).getRealName());
        assertNotEquals("教师甲", result.get(0).getReviewerName());
    }
    @Test void invalidFilterCannotQueryRiskData() {
        assertEquals(400, assertThrows(BizException.class, () -> service.list("INVALID")).getCode());
        verify(risks, never()).selectTeacherList(anyLong(), any());
    }
    @Test void foreignRiskDoesNotReachWriteOrAudit() {
        when(risks.selectOne(any())).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> service.review(20L, request("核实"))).getCode());
        verifyNoInteractions(users, classes, students, logs);
        verify(risks, never()).reviewForTeacher(anyLong(),anyLong(),anyLong(),anyString(),anyString(),anyString(),any());
    }
    @Test void reassignedClassIsRejectedAfterStudentLock() {
        var group = new SchoolClass(); group.setTeacherId(9L);
        when(classes.selectForUpdate(10L)).thenReturn(group);
        assertEquals(404, assertThrows(BizException.class, () -> service.review(20L, request("核实"))).getCode());
        verify(risks, never()).reviewForTeacher(anyLong(),anyLong(),anyLong(),anyString(),anyString(),anyString(),any()); verifyNoInteractions(logs);
    }
    @Test void removedMembershipIsRejectedBeforeWrite() {
        when(students.selectForUpdate(4L)).thenReturn(null);
        assertEquals(404, assertThrows(BizException.class, () -> service.review(20L, request("核实"))).getCode());
        verifyNoInteractions(classes, logs);
    }
    @Test void duplicateOrChangedReviewNeverOverwritesPreviousRecord() {
        when(risks.reviewForTeacher(anyLong(),anyLong(),anyLong(),anyString(),anyString(),anyString(),any())).thenReturn(0);
        assertEquals(409, assertThrows(BizException.class, () -> service.review(20L, request("再次审核"))).getCode());
        verifyNoInteractions(logs);
    }
    @Test void reviewAuditsIdsWithoutStoringFreeTextInOperationLog() {
        service.review(20L, request(" 私密的审核备注 "));
        verify(risks).reviewForTeacher(eq(20L),eq(2L),eq(3L),eq("REVIEWED"),eq("CAMPUS_ASSESSMENT"),eq("私密的审核备注"),any());
        verify(logs).insert(argThat((AuditLog log) -> log.getUserId() == 2L
                && log.getDetail().contains("20") && !log.getDetail().contains("私密")));
    }
    @Test void invalidRemarkIsRejectedBeforeQuery() {
        assertEquals(400, assertThrows(BizException.class, () -> service.review(20L, request("a".repeat(501)))).getCode());
        verify(risks, never()).selectOne(any());
    }
    @Test void auditFailureIsNotSwallowed() {
        when(logs.insert(any(AuditLog.class))).thenThrow(new IllegalStateException("audit unavailable"));
        assertThrows(IllegalStateException.class, () -> service.review(20L, request("核实")));
    }
    @Test void nonTeacherCannotReadReviewOrAggregateThroughService() {
        UserContext.set(new CurrentUser(1L, "admin", "ADMIN", "管理员", 0L));
        var dashboard = new DashboardService(mock(AssessmentMapper.class), mock(ScaleRecordMapper.class), risks, users, scope);
        assertEquals(403, assertThrows(BizException.class, () -> service.list(null)).getCode());
        assertEquals(403, assertThrows(BizException.class, () -> service.review(20L, null)).getCode());
        assertEquals(403, assertThrows(BizException.class, dashboard::overview).getCode());
        verify(risks, never()).selectTeacherList(anyLong(), any());
        verify(risks, never()).selectOne(any());
    }
    @Test void needsVerificationSavesWithoutCompletingAndAuditsOnlyIds() {
        var req=request("等待学生回复");req.setReviewSuggestion("NEEDS_VERIFICATION");service.review(20L,req);
        verify(risks).reviewForTeacher(eq(20L),eq(2L),eq(3L),eq("PENDING"),eq("NEEDS_VERIFICATION"),eq("等待学生回复"),any());
        verify(logs).insert(argThat((AuditLog l)->l.getAction().equals("保存待核实记录") && !l.getDetail().contains("回复")));
    }
    @Test void eachCompletionSuggestionCanCompleteReview() {
        for(String code:List.of("CAMPUS_ASSESSMENT","MEDICAL_ASSESSMENT","SUPPORT_PROVIDED")) {
            var req=request("人工核实记录");req.setReviewSuggestion(code);service.review(20L,req);
            verify(risks).reviewForTeacher(eq(20L),eq(2L),eq(3L),eq("REVIEWED"),eq(code),eq("人工核实记录"),any());
        }
    }
    @Test void missingOrNegativeVersionCannotSilentlyUseLatest() {
        for(Long version:new Long[]{null,-1L}) {
            var req=request("核实");req.setExpectedVersion(version);
            assertEquals(400,assertThrows(BizException.class,()->service.review(20L,req)).getCode());
        }
        assertEquals(400,assertThrows(BizException.class,()->service.review(20L,null)).getCode());
        verifyNoInteractions(risks,logs);
    }
    @Test void blankAndMissingExplanationAreRejected() {
        for(String remark:new String[]{null,""," \n\t"})
            assertEquals(400,assertThrows(BizException.class,()->service.review(20L,request(remark))).getCode());
        verifyNoInteractions(risks,logs);
    }
    @Test void invalidSuggestionNeverReachesWrite() {
        for(String code:new String[]{null,"","CONFIRMED_HEALTHY"," CAMPUS_ASSESSMENT"}) {
            var req=request("核实");req.setReviewSuggestion(code);
            assertEquals(400,assertThrows(BizException.class,()->service.review(20L,req)).getCode());
        }
        verifyNoInteractions(risks,logs);
    }
}
