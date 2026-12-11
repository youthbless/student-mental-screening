package com.sms.service.admin;

import com.sms.service.shared.AuditLogWriter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.dto.*;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.*;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HelpResourceServiceTest {
    HelpResourceMapper resources;
    UserMapper users;
    AuditLogMapper logs;
    HelpResourceService service;
    HelpResource row;
    @BeforeEach void setup() {
        resources=mock(HelpResourceMapper.class);users=mock(UserMapper.class);logs=mock(AuditLogMapper.class);
        service=new HelpResourceService(resources,new AdminDataScope(users),new AuditLogWriter(logs));
        UserContext.set(new CurrentUser(1L,"admin","ADMIN","管理员",0L));
        when(users.lockEnabledAdminIds()).thenReturn(List.of(1L));
        row=new HelpResource();row.setId(10L);row.setResourceName("虚构资源");row.setRevision(3L);row.setEnabled(false);
        when(resources.selectForUpdate(10L)).thenReturn(row);when(resources.selectById(10L)).thenReturn(row);
        when(resources.revise(any())).thenReturn(1);when(resources.changeStatus(any())).thenReturn(1);
    }
    @AfterEach void cleanup(){UserContext.clear();}

    @Test void creationDefaultsToDisabledAndAcceptsTextContact() {
        doAnswer(call->{call.<HelpResource>getArgument(0).setId(10L);return 1;}).when(resources).insert(any(HelpResource.class));
        service.save(null,content());
        verify(resources).insert(argThat((HelpResource r)->!r.getEnabled() && r.getRevision()==0 && r.getVerifiedBy()==null
                &&r.getContact().equals("请到虚构测试办公室咨询")));
        verify(logs).insert(any(AuditLog.class));
    }
    @Test void editsUseRevisionAndInvalidateVerificationThroughDedicatedStatement() {
        row.setEnabled(true);row.setVerificationBasis("原核对依据");service.save(10L,content());
        verify(resources).revise(argThat(r->r.getRevision()==3 && r.getDescription().equals("虚构求助说明")));
        verify(resources,never()).updateById(any(HelpResource.class));
        verify(logs).insert(argThat((AuditLog log)->log.getDetail().contains("启用=false")&&log.getDetail().contains("修订号=4")));
    }
    @Test void enablingRecordsRealOperatorAndDateWithoutAffectingStudentHistory() {
        service.setStatus(10L,status(true));
        assertTrue(row.getEnabled());assertEquals(1L,row.getVerifiedBy());assertEquals(LocalDate.now(),row.getVerifiedOn());
        assertNotNull(row.getVerifiedAt());verify(resources).changeStatus(row);
        verify(logs).insert(argThat((AuditLog log)->!log.getDetail().contains("测试核对依据")));
    }
    @Test void enablingRequiresBasisAndDate() {
        var noBasis=status(true);noBasis.setVerificationBasis(" ");assertThrows(BizException.class,()->service.setStatus(10L,noBasis));
        var noDate=status(true);noDate.setVerifiedOn(null);assertThrows(BizException.class,()->service.setStatus(10L,noDate));
        verify(resources,never()).changeStatus(any());verifyNoInteractions(logs);
    }
    @Test void disablingNeedsNoNewBasisButReenablingDoes() {
        row.setEnabled(true);row.setVerifiedOn(LocalDate.now().minusDays(1));row.setVerificationBasis("旧依据");
        var disable=status(false);disable.setVerificationBasis(null);disable.setVerifiedOn(null);service.setStatus(10L,disable);
        assertFalse(row.getEnabled());assertEquals("旧依据",row.getVerificationBasis());
        var enable=status(true);enable.setVerificationBasis(null);
        assertThrows(BizException.class,()->service.setStatus(10L,enable));
    }
    @Test void staleEditAndStatusCannotOverwriteNewerResource() {
        row.setRevision(4L);
        assertEquals(409,assertThrows(BizException.class,()->service.save(10L,content())).getCode());
        assertEquals(409,assertThrows(BizException.class,()->service.setStatus(10L,status(true))).getCode());
        verify(resources,never()).revise(any());verify(resources,never()).changeStatus(any());verifyNoInteractions(logs);
    }
    @Test void operatorWhoLostAdministratorStatusCannotWrite() {
        when(users.lockEnabledAdminIds()).thenReturn(List.of(2L));
        assertEquals(403,assertThrows(BizException.class,()->service.save(null,content())).getCode());
        assertEquals(403,assertThrows(BizException.class,()->service.setStatus(10L,status(true))).getCode());
        verifyNoInteractions(resources,logs);
    }
    @Test void missingRevisionForEditIsRejected() {
        var missing=content();missing.setExpectedRevision(null);assertThrows(BizException.class,()->service.save(10L,missing));
        verifyNoInteractions(logs);
    }
    @Test void studentReadUsesOnlyPublicProjectionWithNoConsentOrManagementChecks() {
        service.studentList(1,10);verify(resources).selectStudentPage(any(Page.class));verifyNoInteractions(users,logs);
    }
    @Test void conditionalFailureOrAuditFailureAbortsTransactionalWrite() {
        when(resources.revise(any())).thenReturn(0);
        assertEquals(409,assertThrows(BizException.class,()->service.save(10L,content())).getCode());verifyNoInteractions(logs);
        when(resources.revise(any())).thenReturn(1);doThrow(new IllegalStateException("audit unavailable")).when(logs).insert(any(AuditLog.class));
        assertThrows(IllegalStateException.class,()->service.save(10L,content()));
    }
    @Test void paginationSearchAndMissingTargetsHaveExplicitErrors() {
        assertThrows(BizException.class,()->service.list(0,10,null,null));assertThrows(BizException.class,()->service.studentList(1,51));
        assertThrows(BizException.class,()->service.list(1,10,"字".repeat(81),null));
        assertEquals(404,assertThrows(BizException.class,()->service.detail(999L)).getCode());
        assertEquals(404,assertThrows(BizException.class,()->service.save(999L,content())).getCode());
    }
    @Test void unchangedStatusDoesNotOverwritePreviousVerificationOrWriteAudit() {
        var result=service.setStatus(10L,status(false));assertSame(row,result);
        verify(resources,never()).changeStatus(any());verifyNoInteractions(logs);
    }
    HelpResourceSaveRequest content(){var r=new HelpResourceSaveRequest();r.setExpectedRevision(3L);r.setResourceName("虚构资源");r.setContact("请到虚构测试办公室咨询");r.setDescription("虚构求助说明");return r;}
    HelpResourceStatusRequest status(boolean enabled){var r=new HelpResourceStatusRequest();r.setExpectedRevision(3L);r.setEnabled(enabled);r.setVerificationBasis("测试核对依据");r.setVerifiedOn(LocalDate.now());return r;}
}
