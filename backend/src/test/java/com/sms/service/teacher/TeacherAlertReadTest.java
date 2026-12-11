package com.sms.service.teacher;

import com.sms.service.shared.AuditLogWriter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.mapper.*;
import com.sms.mapper.projection.RiskEvidenceRow;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import org.junit.jupiter.api.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TeacherAlertReadTest {
    RiskRecordMapper risks=mock(RiskRecordMapper.class);
    RiskRecordService service=new RiskRecordService(risks,mock(UserMapper.class),mock(SchoolClassMapper.class),
            mock(ClassStudentMapper.class),new AuditLogWriter(mock(AuditLogMapper.class)),new TeacherDataScope());
    @BeforeEach void login(){UserContext.set(new CurrentUser(2L,"teacher","COUNSELOR","教师",0L));}
    @AfterEach void cleanup(){UserContext.clear();}
    @Test void pageBindsCurrentTeacherAndEscapesLiteralSearch() {
        var data=new Page<RiskEvidenceRow>(2,10,11);data.setRecords(List.of(new RiskEvidenceRow()));
        when(risks.selectTeacherPage(any(),eq(2L),eq("PENDING"),eq(9L),eq("%\\_\\%%"))).thenReturn(data);
        var result=service.page(2,10," PENDING ",9L,"_%");
        assertEquals(11,result.getTotal());assertEquals(2,result.getCurrent());assertEquals(1,result.getRecords().size());
    }
    @Test void badFiltersNeverQueryDatabase() {
        assertThrows(BizException.class,()->service.page(0,10,null,null,null));
        assertThrows(BizException.class,()->service.page(1,51,null,null,null));
        assertThrows(BizException.class,()->service.page(1,10,"bad",null,null));
        assertThrows(BizException.class,()->service.page(1,10,null,0L,null));
        assertThrows(BizException.class,()->service.page(1,10,null,null,"a".repeat(81)));
        verifyNoInteractions(risks);
    }
    @Test void detailRechecksScopeAndHidesExistenceOutsideScope() {
        assertEquals(404,assertThrows(BizException.class,()->service.evidence(8L)).getCode());
        verify(risks).selectTeacherEvidence(2L,8L);
        assertEquals(400,assertThrows(BizException.class,()->service.evidence(-1L)).getCode());
    }
    @Test void wrongRolesAndAnonymousCannotReadNewEndpoints() {
        for(String role:new String[]{"ADMIN","STUDENT"}) {
            UserContext.set(new CurrentUser(1L,"other",role,"其他",0L));
            assertEquals(403,assertThrows(BizException.class,()->service.evidence(8L)).getCode());
            assertEquals(403,assertThrows(BizException.class,()->service.page(1,10,null,null,null)).getCode());
        }
        UserContext.clear();assertEquals(401,assertThrows(BizException.class,()->service.evidence(8L)).getCode());
        verifyNoInteractions(risks);
    }
}
