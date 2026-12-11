package com.sms.service.shared;

import com.sms.service.teacher.TeacherDataScope;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.dto.ScreeningTaskPublishRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.vo.StudentTaskVO;
import org.junit.jupiter.api.*;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ScreeningTaskServiceTest {
    private ScreeningTaskMapper tasks;
    private UserMapper users;
    private SchoolClassMapper classes;
    private AuditLogMapper audits;
    private ScreeningTaskService service;
    private final LocalDateTime now=LocalDateTime.of(2026,10,16,12,0);

    @BeforeEach void setup() {
        tasks=mock(ScreeningTaskMapper.class); users=mock(UserMapper.class); classes=mock(SchoolClassMapper.class);
        audits=mock(AuditLogMapper.class); var scope=mock(TeacherDataScope.class);
        when(scope.teacherId()).thenReturn(2L);
        service=new ScreeningTaskService(tasks,classes,users,new AuditLogWriter(audits),scope);
        lenient().when(users.lockEnabledAdminIds()).thenReturn(List.of(1L));
        User teacher=new User(); teacher.setRole("COUNSELOR");
        lenient().when(users.selectForUpdate(2L)).thenReturn(teacher);
        SchoolClass group=new SchoolClass(); group.setId(10L); group.setTeacherId(2L);
        lenient().when(classes.selectForUpdate(10L)).thenReturn(group);
        lenient().when(tasks.databaseNow()).thenReturn(now);
        lenient().when(tasks.insert(any(ScreeningTask.class))).thenAnswer(i->{i.<ScreeningTask>getArgument(0).setId(30L); return 1;});
        lenient().when(tasks.snapshot(30L,10L)).thenReturn(2);
    }
    private ScreeningTaskPublishRequest request() {
        var req=new ScreeningTaskPublishRequest(); req.setClassId(10L); req.setTitle("期中筛查"); req.setDeadline(now.plusDays(1)); return req;
    }
    @Test void publicationLocksRelationsThenSnapshotsAndAudits() {
        assertEquals(30L,service.publish(request()));
        var order=inOrder(users,classes,tasks,audits);
        order.verify(users).lockEnabledAdminIds(); order.verify(users).selectForUpdate(2L);
        order.verify(classes).selectForUpdate(10L); order.verify(tasks).databaseNow();
        order.verify(tasks).insert(any(ScreeningTask.class)); order.verify(tasks).snapshot(30L,10L); order.verify(audits).insert(any(AuditLog.class));
    }
    @Test void reassignedClassCannotBePublishedByPreviousTeacher() {
        SchoolClass foreign=new SchoolClass(); foreign.setId(10L); foreign.setTeacherId(3L);
        when(classes.selectForUpdate(10L)).thenReturn(foreign);
        assertEquals(404,assertThrows(BizException.class,()->service.publish(request())).getCode());
        verifyNoInteractions(tasks,audits);
    }
    @Test void teacherRoleIsRecheckedAfterWaitingForAdministrativeLock() {
        User changed=new User(); changed.setRole("STUDENT"); when(users.selectForUpdate(2L)).thenReturn(changed);
        assertEquals(403,assertThrows(BizException.class,()->service.publish(request())).getCode());
        verifyNoInteractions(tasks,classes,audits);
    }
    @Test void deadlineAtServerNowIsAlreadyClosed() {
        var req=request(); req.setDeadline(now);
        assertEquals(400,assertThrows(BizException.class,()->service.publish(req)).getCode());
        verify(tasks,never()).insert(any(ScreeningTask.class)); verifyNoInteractions(audits);
    }
    @Test void emptyClassCannotLeaveSuccessfulPublication() {
        when(tasks.snapshot(30L,10L)).thenReturn(0);
        assertThrows(BizException.class,()->service.publish(request())); verifyNoInteractions(audits);
    }
    @Test void studentCannotInventAssignmentOrUseSomeoneElsesBatch() {
        assertEquals(404,assertThrows(BizException.class,()->service.requireOpen(7L,"forged")).getCode());
        verify(tasks,never()).databaseNow();
    }
    @Test void deadlineIsCheckedUsingDatabaseClockForEverySubmission() {
        var assigned=new StudentTaskVO(); assigned.setDeadline(now);
        when(tasks.assignedBatch(7L,"fixed")).thenReturn(assigned);
        assertEquals(409,assertThrows(BizException.class,()->service.requireOpen(7L,"fixed")).getCode());
        assigned.setDeadline(now.plusSeconds(1)); service.requireOpen(7L,"fixed");
    }
    @Test void expiredAssignmentsRemainReadable() {
        var assigned=new StudentTaskVO(); assigned.setDeadline(now.minusDays(1));
        when(tasks.studentTask(7L,30L)).thenReturn(assigned);
        assertSame(assigned,service.studentTask(7L,30L));
        verify(tasks,never()).databaseNow();
    }
    @Test void paginationIsBoundedAndStudentIdentityIsBound() {
        assertThrows(BizException.class,()->service.studentList(7L,0,10));
        assertThrows(BizException.class,()->service.teacherList(1,51,null));
        service.studentList(7L,1,10); verify(tasks).studentPage(any(Page.class),eq(7L));
        service.teacherList(1,10,null); verify(tasks).teacherPage(any(Page.class),eq(2L),isNull());
    }
}
