package com.sms.service.admin;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.*;
import com.sms.dto.AdminAuditLogQuery;
import com.sms.mapper.AuditLogMapper;
import com.sms.mapper.projection.AdminAuditLogRow;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminAuditLogServiceTest {
    AuditLogMapper logs;
    AdminAuditLogService service;
    @BeforeEach void setup(){logs=mock(AuditLogMapper.class);service=new AdminAuditLogService(logs);when(logs.selectAdminPage(any(),any(),any(),any())).thenReturn(new Page<>(1,10,0));}
    @Test void allowedActionsExcludeTeacherAndUnknownHistory() {
        assertTrue(service.actions().containsAll(List.of("用户登录","创建账号","学生移班","启用知识内容","修订求助资源")));
        assertFalse(service.actions().contains("风险审核"));assertFalse(service.actions().contains("保存待核实记录"));assertFalse(service.actions().contains("发布筛查任务"));
        assertThrows(UnsupportedOperationException.class,()->service.actions().add("未知动作"));
    }
    @Test void actionCannotRequestTeacherOrArbitraryEntries() {
        for(String action:List.of("风险审核","发布筛查任务","自由正文")) {
            var q=new AdminAuditLogQuery();q.setAction(action);assertEquals(400,assertThrows(BizException.class,()->service.list(q)).getCode());
        }
        verifyNoInteractions(logs);
    }
    @Test void reversedOrUnsupportedDatesAreExplicitErrors() {
        var q=new AdminAuditLogQuery();q.setStartDate(LocalDate.of(2026,10,24));q.setEndDate(LocalDate.of(2026,10,23));assertThrows(BizException.class,()->service.list(q));
        var year=new AdminAuditLogQuery();year.setStartDate(LocalDate.of(999,1,1));assertThrows(BizException.class,()->service.list(year));
        var valid=new AdminAuditLogQuery();valid.setEndDate(LocalDate.of(9999,12,31));assertDoesNotThrow(()->service.list(valid));
    }
    @Test void searchEscapesWildcardsAndPreservesExactOperatorId() {
        var q=new AdminAuditLogQuery();q.setOperatorKeyword("  %_\\  ");q.setOperatorId(999L);q.setAction(" 启用求助资源 ");service.list(q);
        verify(logs).selectAdminPage(any(),argThat(value->value.getOperatorId()==999&&"启用求助资源".equals(value.getAction())),eq("%\\%\\_\\\\%"),eq(service.actions()));
    }
    @Test void safeMetadataIsSelectedOnlyForMatchingActionCategory() {
        var account=row("重置密码");account.setAccountTarget("12");account.setKnowledgeTarget("999");account.setEnabled(true);
        var knowledge=row("启用知识内容");knowledge.setKnowledgeTarget("20");knowledge.setContentVersion("3");knowledge.setRevision("99");knowledge.setEnabled(true);
        var resource=row("修订求助资源");resource.setResourceTarget("30");resource.setRevision("7");resource.setContentVersion("88");resource.setEnabled(false);
        when(logs.selectAdminPage(any(),any(),any(),any())).thenReturn(page(account,knowledge,resource));
        var result=service.list(new AdminAuditLogQuery()).getRecords();
        assertEquals("12",result.get(0).getTargetId());assertNull(result.get(0).getEnabled());
        assertEquals("20",result.get(1).getTargetId());assertEquals("3",result.get(1).getContentVersion());assertNull(result.get(1).getRevision());
        assertEquals("30",result.get(2).getTargetId());assertEquals("7",result.get(2).getRevision());assertNull(result.get(2).getContentVersion());assertFalse(result.get(2).getEnabled());
    }
    @Test void unknownActorAndMissingAccountRemainDistinctWithoutInventedIdentity() {
        var unknown=row("用户登录");unknown.setUserId(null);unknown.setOperatorExists(false);unknown.setCreatedAt(null);unknown.setAccountTarget("888");
        var missing=row("创建账号");missing.setUserId(999L);missing.setOperatorExists(false);
        when(logs.selectAdminPage(any(),any(),any(),any())).thenReturn(page(unknown,missing));var result=service.list(new AdminAuditLogQuery()).getRecords();
        assertNull(result.get(0).getUserId());assertNull(result.get(0).getTargetId());assertNull(result.get(0).getCreatedAt());
        assertEquals(999L,result.get(1).getUserId());assertFalse(result.get(1).getOperatorExists());assertNull(result.get(1).getOperatorUsername());
    }
    @Test void paginationTotalsAndEmptyResultAreRetained() {
        var data=new Page<AdminAuditLogRow>(2,10,31);data.setRecords(List.of(row("更新班级")));when(logs.selectAdminPage(any(),any(),any(),any())).thenReturn(data);
        var q=new AdminAuditLogQuery();q.setPage(2);var result=service.list(q);assertEquals(31,result.getTotal());assertEquals(2,result.getCurrent());assertEquals(1,result.getRecords().size());
    }
    AdminAuditLogRow row(String action){var row=new AdminAuditLogRow();row.setId(1L);row.setAction(action);row.setCreatedAt(LocalDateTime.now());return row;}
    Page<AdminAuditLogRow> page(AdminAuditLogRow...rows){var page=new Page<AdminAuditLogRow>(1,10,rows.length);page.setRecords(List.of(rows));return page;}
}
