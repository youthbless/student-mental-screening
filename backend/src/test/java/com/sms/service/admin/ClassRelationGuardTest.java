package com.sms.service.admin;

import com.sms.common.BizException;
import com.sms.entity.ClassStudent;
import com.sms.entity.User;
import com.sms.mapper.ClassStudentMapper;
import com.sms.mapper.SchoolClassMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ClassRelationGuardTest {
    SchoolClassMapper classes=mock(SchoolClassMapper.class);
    ClassStudentMapper students=mock(ClassStudentMapper.class);
    ClassRelationGuard guard=new ClassRelationGuard(classes,students);

    @Test void responsibleTeacherMustBeReassignedBeforeDisableOrRoleChange() {
        when(classes.selectCount(any())).thenReturn(1L);
        User teacher=user("COUNSELOR");
        assertThrows(BizException.class,()->guard.beforeStatusChange(teacher,false));
        assertThrows(BizException.class,()->guard.beforeRoleChange(teacher,"ADMIN"));
    }
    @Test void teacherWithoutClassesMayBeDisabledOrChangeRole() {
        User teacher=user("COUNSELOR");
        assertDoesNotThrow(()->guard.beforeStatusChange(teacher,false));
        assertDoesNotThrow(()->guard.beforeRoleChange(teacher,"STUDENT"));
    }
    @Test void enrolledStudentMustLeaveClassBeforeRoleChange() {
        when(students.selectById(7L)).thenReturn(new ClassStudent());
        assertThrows(BizException.class,()->guard.beforeRoleChange(user("STUDENT"),"COUNSELOR"));
    }
    @Test void disablingStudentDoesNotRemoveMembership() {
        guard.beforeStatusChange(user("STUDENT"),false); verifyNoInteractions(classes,students);
    }
    @Test void unchangedRoleDoesNotRequireUnbinding() {
        guard.beforeRoleChange(user("STUDENT"),"STUDENT");
        guard.beforeRoleChange(user("COUNSELOR"),"COUNSELOR"); verifyNoInteractions(classes,students);
    }
    private User user(String role) { User user=new User(); user.setId(7L); user.setRole(role); return user; }
}
