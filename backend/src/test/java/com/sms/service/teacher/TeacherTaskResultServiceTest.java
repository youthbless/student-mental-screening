package com.sms.service.teacher;

import com.sms.service.shared.ConsentService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.mapper.TeacherTaskResultMapper;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TeacherTaskResultServiceTest {
    TeacherTaskResultMapper mapper=mock(TeacherTaskResultMapper.class);
    TeacherTaskResultService service=new TeacherTaskResultService(mapper,new TeacherDataScope());
    @BeforeEach void login() { UserContext.set(new CurrentUser(2L,"teacher","COUNSELOR","教师",0L)); }
    @AfterEach void cleanup() { UserContext.clear(); }

    @Test void bindsIdentityConsentAndLiteralSearchToRepeatedScopedQuery() {
        when(mapper.ownedTask(7L,2L)).thenReturn(7L);
        service.results(7L,2,10," _%\\ ");
        ArgumentCaptor<Page> page=ArgumentCaptor.forClass(Page.class);
        verify(mapper).results(page.capture(),eq(7L),eq(2L),eq("%\\_\\%\\\\%"),eq(ConsentService.VERSION));
        assertEquals(2,page.getValue().getCurrent()); assertFalse(page.getValue().optimizeCountSql());
    }
    @Test void foreignOrMissingTaskDoesNotQueryResults() {
        when(mapper.ownedTask(7L,2L)).thenReturn(null);
        assertEquals(404,assertThrows(BizException.class,()->service.results(7L,1,10,null)).getCode());
        verify(mapper,never()).results(any(),any(),any(),any(),any());
    }
    @Test void invalidParametersCannotReachDatabase() {
        assertThrows(BizException.class,()->service.results(null,1,10,null));
        assertThrows(BizException.class,()->service.results(-1L,1,10,null));
        assertThrows(BizException.class,()->service.results(7L,0,10,null));
        assertThrows(BizException.class,()->service.results(7L,1,51,null));
        assertThrows(BizException.class,()->service.results(7L,1,0,null));
        assertThrows(BizException.class,()->service.results(7L,1,10,"a".repeat(81)));
        verifyNoInteractions(mapper);
    }
    @Test void emptySearchIsNotAnUnboundedClientExpression() {
        when(mapper.ownedTask(7L,2L)).thenReturn(7L);
        service.results(7L,1,50,"   ");
        verify(mapper).results(any(),eq(7L),eq(2L),isNull(),eq(ConsentService.VERSION));
    }
    @Test void wrongRolesAndAnonymousAreRejectedBeforeQueries() {
        for (String role:new String[]{"ADMIN","STUDENT"}) {
            UserContext.set(new CurrentUser(1L,"other",role,"其他",0L));
            assertEquals(403,assertThrows(BizException.class,()->service.results(7L,1,10,null)).getCode());
        }
        UserContext.clear();
        assertEquals(401,assertThrows(BizException.class,()->service.results(7L,1,10,null)).getCode());
        verifyNoInteractions(mapper);
    }
}
