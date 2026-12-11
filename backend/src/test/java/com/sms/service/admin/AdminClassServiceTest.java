package com.sms.service.admin;

import com.sms.service.shared.AuditLogWriter;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.common.BizException;
import com.sms.dto.SchoolClassSaveRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.springframework.dao.DuplicateKeyException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminClassServiceTest {
    SchoolClassMapper classes;
    ClassStudentMapper students;
    UserMapper users;
    AuditLogMapper logs;
    AdminClassService service;

    @BeforeAll static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, SchoolClass.class);
        TableInfoHelper.initTableInfo(assistant, ClassStudent.class);
    }
    @BeforeEach void setup() {
        classes=mock(SchoolClassMapper.class); students=mock(ClassStudentMapper.class);
        users=mock(UserMapper.class); logs=mock(AuditLogMapper.class);
        service=new AdminClassService(classes, students, users, new AdminDataScope(users), new AuditLogWriter(logs));
        UserContext.set(new CurrentUser(1L,"admin","ADMIN","管理员",0L));
        when(users.lockEnabledAdminIds()).thenReturn(List.of(1L));
        when(users.selectForUpdate(2L)).thenReturn(user(2,"COUNSELOR"));
        when(users.selectForUpdate(3L)).thenReturn(user(3,"STUDENT"));
        when(classes.selectForUpdate(10L)).thenReturn(group(10));
    }
    @AfterEach void cleanup() { UserContext.clear(); }

    @Test void createsClassWithOneTeacherAndAllowsSameTeacherAcrossClasses() {
        doAnswer(call -> { call.<SchoolClass>getArgument(0).setId(10L); return 1; }).when(classes).insert(any(SchoolClass.class));
        assertEquals(2L, service.save(null, request("班级一",2)).getTeacherId());
        assertEquals(2L, service.save(null, request("班级二",2)).getTeacherId());
        verify(classes,times(2)).insert(any(SchoolClass.class));
        verify(logs,times(2)).insert(any(AuditLog.class));
    }
    @Test void invalidTeacherRoleOrDisabledTeacherIsRejected() {
        assertThrows(BizException.class, () -> service.save(null,request("班级一",3)));
        User disabled=user(2,"COUNSELOR"); disabled.setEnabled(false);
        when(users.selectForUpdate(2L)).thenReturn(disabled);
        assertThrows(BizException.class, () -> service.save(null,request("班级一",2)));
        verify(classes,never()).insert(any(SchoolClass.class));
    }
    @Test void duplicateClassNameIsBusinessErrorAndNoAuditIsWritten() {
        when(classes.insert(any(SchoolClass.class))).thenThrow(new DuplicateKeyException("duplicate"));
        assertEquals(400,assertThrows(BizException.class,()->service.save(null,request("班级一",2))).getCode());
        verifyNoInteractions(logs);
    }
    @Test void renamingClassKeepsItsIdentityAndMemberships() {
        var result=service.save(10L,request("新班名",2));
        assertEquals(10L,result.getId()); assertEquals("新班名",result.getClassName());
        verify(classes).updateById(any(SchoolClass.class)); verifyNoInteractions(students);
    }
    @Test void cannotDeleteClassWithStudents() {
        when(students.selectCount(any())).thenReturn(1L);
        assertThrows(BizException.class,()->service.delete(10L));
        verify(classes,never()).deleteById(anyLong()); verifyNoInteractions(logs);
    }
    @Test void emptyClassCanBeDeletedWithoutDeletingAccounts() {
        service.delete(10L); verify(classes).deleteById(10L);
        verify(users,never()).deleteById(anyLong()); verify(logs).insert(any(AuditLog.class));
    }
    @Test void unassignedStudentIsAddedAndTeacherCannotBeAddedAsStudent() {
        service.assign(10L,3L,null);
        verify(students).insert(argThat((ClassStudent row)->row.getStudentId()==3 && row.getClassId()==10));
        assertThrows(BizException.class,()->service.assign(10L,2L,null));
    }
    @Test void transferUpdatesOneMembershipWithoutDeletingHistoryOrUser() {
        ClassStudent relation=relation(11);
        when(students.selectById(3L)).thenReturn(relation);
        service.assign(10L,3L,11L);
        assertEquals(10L,relation.getClassId());
        verify(students).updateById(relation);
        verify(students,never()).deleteById(anyLong()); verify(users,never()).updateById(any(User.class));
    }
    @Test void staleTransferCannotOverwriteChangedRelationship() {
        when(students.selectById(3L)).thenReturn(relation(12));
        assertEquals(409,assertThrows(BizException.class,()->service.assign(10L,3L,11L)).getCode());
        verify(students,never()).updateById(any(ClassStudent.class)); verifyNoInteractions(logs);
    }
    @Test void assignmentToSameClassIsNoOp() {
        when(students.selectById(3L)).thenReturn(relation(10));
        service.assign(10L,3L,10L); verifyNoInteractions(logs);
        verify(students,never()).updateById(any(ClassStudent.class));
    }
    @Test void disabledStudentCannotBeNewlyAssignedButCanBeRemoved() {
        User disabled=user(3,"STUDENT"); disabled.setEnabled(false);
        when(users.selectForUpdate(3L)).thenReturn(disabled);
        assertThrows(BizException.class,()->service.assign(10L,3L,null));
        when(students.selectById(3L)).thenReturn(relation(10));
        service.remove(10L,3L); verify(students).deleteById(3L);
    }
    @Test void staleRemovalDoesNotRemoveStudentFromAnotherClass() {
        when(students.selectById(3L)).thenReturn(relation(11));
        assertEquals(409,assertThrows(BizException.class,()->service.remove(10L,3L)).getCode());
        verify(students,never()).deleteById(anyLong());
    }
    @Test void queuedOperatorWhoLostAdminPermissionCannotMutate() {
        when(users.lockEnabledAdminIds()).thenReturn(List.of(9L));
        assertEquals(403,assertThrows(BizException.class,()->service.save(null,request("班级一",2))).getCode());
        verifyNoInteractions(classes,students,logs);
    }
    @Test void invalidPaginationAndMissingTargetsAreRejected() {
        assertThrows(BizException.class,()->service.list(0,10,null));
        assertThrows(BizException.class,()->service.candidates(1,999,null));
        assertThrows(BizException.class,()->service.list(1,10,"a".repeat(81)));
        assertEquals(404,assertThrows(BizException.class,()->service.members(999L,1,10,null)).getCode());
        assertEquals(404,assertThrows(BizException.class,()->service.save(null,request("班级一",999))).getCode());
    }
    private SchoolClassSaveRequest request(String name,long teacher) {
        var result=new SchoolClassSaveRequest(); result.setClassName(name); result.setTeacherId(teacher); return result;
    }
    private User user(long id,String role) { User user=new User(); user.setId(id); user.setRole(role); return user; }
    private SchoolClass group(long id) { SchoolClass group=new SchoolClass(); group.setId(id); group.setClassName("原班名"); group.setTeacherId(2L); return group; }
    private ClassStudent relation(long classId) { ClassStudent relation=new ClassStudent(); relation.setStudentId(3L); relation.setClassId(classId); return relation; }
}
