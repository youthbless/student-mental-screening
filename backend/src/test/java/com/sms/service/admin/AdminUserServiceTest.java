package com.sms.service.admin;

import com.sms.service.shared.AuditLogWriter;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.common.BizException;
import com.sms.dto.AdminUserCreateRequest;
import com.sms.entity.AuditLog;
import com.sms.entity.User;
import com.sms.mapper.AuditLogMapper;
import com.sms.mapper.UserMapper;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminUserServiceTest {
    UserMapper users;
    AuditLogMapper logs;
    AdminUserService service;

    @BeforeAll static void tableMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @BeforeEach void setup() {
        users = mock(UserMapper.class);
        logs = mock(AuditLogMapper.class);
        service = new AdminUserService(users, new AdminDataScope(users), new AuditLogWriter(logs), mock(ClassRelationGuard.class));
        UserContext.set(new CurrentUser(1L, "admin", "ADMIN", "管理员", 0L));
        when(users.lockEnabledAdminIds()).thenReturn(List.of(1L));
        when(users.selectCount(any())).thenReturn(0L);
    }

    @AfterEach void clear() { UserContext.clear(); }

    @Test void createHashesPasswordAndAuditsOnlyIdentity() {
        doAnswer(invocation -> { invocation.<User>getArgument(0).setId(7L); return 1; }).when(users).insert(any(User.class));
        var result = service.create(request("STUDENT", "20260002"));
        ArgumentCaptor<User> created = ArgumentCaptor.forClass(User.class);
        verify(users).insert(created.capture());
        assertTrue(new BCryptPasswordEncoder().matches("ExamplePass123!", created.getValue().getPassword()));
        assertTrue(result.getEnabled());
        assertEquals(0L, created.getValue().getTokenVersion());
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        verify(logs).insert(audit.capture());
        assertEquals(1L, audit.getValue().getUserId());
        assertTrue(audit.getValue().getDetail().contains("7"));
        assertFalse(audit.getValue().getDetail().contains("ExamplePass123!"));
    }

    @Test void studentRequiresNumberAndNonStudentDoesNot() {
        assertThrows(BizException.class, () -> service.create(request("STUDENT", null)));
        verify(users, never()).insert(any(User.class));
        assertDoesNotThrow(() -> service.create(request("COUNSELOR", null)));
    }

    @Test void invalidRolesAndOversizedUtf8PasswordsAreRejected() {
        assertThrows(BizException.class, () -> service.create(request("SUPERADMIN", null)));
        var request = request("ADMIN", null);
        request.setPassword("密".repeat(25));
        assertThrows(BizException.class, () -> service.create(request));
        verify(users, never()).insert(any(User.class));
    }

    @Test void uniqueIndexConflictsBecomeBusinessErrors() {
        when(users.insert(any(User.class))).thenThrow(new DuplicateKeyException("duplicate"));
        var error = assertThrows(BizException.class, () -> service.create(request("STUDENT", "20260002")));
        assertEquals(400, error.getCode());
        verifyNoInteractions(logs);
    }

    @Test void cannotDisableOrDemoteLastEnabledAdministrator() {
        when(users.selectForUpdate(1L)).thenReturn(account(1L, "ADMIN"));
        assertThrows(BizException.class, () -> service.setEnabled(1L, false));
        assertThrows(BizException.class, () -> service.setRole(1L, "COUNSELOR", null));
        verify(users, never()).updateById(any(User.class));
        verifyNoInteractions(logs);
    }

    @Test void anotherEnabledAdministratorAllowsDemotionAndRevokesSession() {
        when(users.lockEnabledAdminIds()).thenReturn(List.of(1L, 2L));
        User target = account(2L, "ADMIN");
        when(users.selectForUpdate(2L)).thenReturn(target);
        service.setRole(2L, "COUNSELOR", null);
        assertEquals("COUNSELOR", target.getRole());
        assertEquals(1L, target.getTokenVersion());
        verify(users).updateById(target);
    }

    @Test void disableAndReenableNeverRestoreAnOldSession() {
        User target = account(7L, "STUDENT");
        when(users.selectForUpdate(7L)).thenReturn(target);
        service.setEnabled(7L, false);
        assertFalse(target.getEnabled());
        assertEquals(1L, target.getTokenVersion());
        service.setEnabled(7L, true);
        assertTrue(target.getEnabled());
        assertEquals(2L, target.getTokenVersion());
    }

    @Test void noOpStatusChangeDoesNotRevokeOrAudit() {
        when(users.selectForUpdate(7L)).thenReturn(account(7L, "STUDENT"));
        service.setEnabled(7L, true);
        verify(users, never()).updateById(any(User.class));
        verifyNoInteractions(logs);
    }

    @Test void roleConversionPreservesIdentityAndHistoricalStudentNumber() {
        User target = account(7L, "STUDENT");
        target.setStudentNo("original-number");
        when(users.selectForUpdate(7L)).thenReturn(target);
        service.setRole(7L, "COUNSELOR", "replacement-number");
        assertEquals(7L, target.getId());
        assertEquals("original-number", target.getStudentNo());
        assertEquals(1L, target.getTokenVersion());
    }

    @Test void assigningStudentRoleRequiresAnAvailableNumber() {
        User target = account(7L, "COUNSELOR");
        when(users.selectForUpdate(7L)).thenReturn(target);
        assertThrows(BizException.class, () -> service.setRole(7L, "STUDENT", null));
        when(users.selectCount(any())).thenReturn(1L);
        assertThrows(BizException.class, () -> service.setRole(7L, "STUDENT", "taken"));
        when(users.selectCount(any())).thenReturn(0L);
        service.setRole(7L, "STUDENT", "new-number");
        assertEquals("new-number", target.getStudentNo());
    }

    @Test void resetPasswordHashesAndRevokesWithoutLoggingPassword() {
        User target = account(7L, "STUDENT");
        when(users.selectForUpdate(7L)).thenReturn(target);
        service.resetPassword(7L, "NewPassword123!");
        assertTrue(new BCryptPasswordEncoder().matches("NewPassword123!", target.getPassword()));
        assertEquals(1L, target.getTokenVersion());
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        verify(logs).insert(audit.capture());
        assertFalse(audit.getValue().getDetail().contains("NewPassword123!"));
    }

    @Test void callerWhoLostAdminRoleCannotPerformAQueuedMutation() {
        when(users.lockEnabledAdminIds()).thenReturn(List.of(2L));
        assertEquals(403, assertThrows(BizException.class, () -> service.resetPassword(7L, "NewPassword123!")).getCode());
        verify(users, never()).selectForUpdate(anyLong());
    }

    @Test void unknownAccountsAndUnboundedQueriesAreRejected() {
        assertEquals(404, assertThrows(BizException.class, () -> service.setEnabled(99L, false)).getCode());
        assertThrows(BizException.class, () -> service.list(0, 10, null, null, null));
        assertThrows(BizException.class, () -> service.list(1, 10000, null, null, null));
        assertThrows(BizException.class, () -> service.list(1, 10, null, "ROOT", null));
    }

    private AdminUserCreateRequest request(String role, String number) {
        var request = new AdminUserCreateRequest();
        request.setUsername("new-user"); request.setRealName("测试用户");
        request.setPassword("ExamplePass123!"); request.setRole(role); request.setStudentNo(number);
        return request;
    }

    private User account(long id, String role) {
        User user = new User(); user.setId(id); user.setRole(role); user.setUsername("user" + id);
        return user;
    }
}
