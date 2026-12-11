package com.sms.service.teacher;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.entity.SchoolClass;
import com.sms.mapper.ClassStudentMapper;
import com.sms.mapper.SchoolClassMapper;
import com.sms.security.CurrentUser;
import com.sms.security.UserContext;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TeacherClassServiceTest {
    SchoolClassMapper classes = mock(SchoolClassMapper.class);
    ClassStudentMapper students = mock(ClassStudentMapper.class);
    TeacherClassService service = new TeacherClassService(classes, students, new TeacherDataScope());

    @BeforeAll static void metadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), SchoolClass.class);
    }
    @BeforeEach void login() { UserContext.set(new CurrentUser(2L, "teacher", "COUNSELOR", "教师", 0L)); }
    @AfterEach void cleanup() { UserContext.clear(); }

    @Test void readsTeacherIdFromCurrentIdentityRatherThanRequest() {
        service.list(1, 10, null);
        verify(classes).selectTeacherPage(any(Page.class), eq(2L), isNull());
    }
    @Test void filtersLiteralSearchAndRestrictsMemberQueryAgain() {
        when(classes.selectOne(any())).thenReturn(new SchoolClass());
        service.members(10L, 2, 10, "_%");
        verify(students).selectTeacherStudents(any(Page.class), eq(10L), eq(2L), eq("%\\_\\%%"));
    }
    @Test void foreignOrMissingClassNeverQueriesMembers() {
        assertEquals(404, assertThrows(BizException.class, () -> service.members(11L, 1, 10, null)).getCode());
        verifyNoInteractions(students);
    }
    @Test void paginationAndSearchAreBounded() {
        assertThrows(BizException.class, () -> service.list(0, 10, null));
        assertThrows(BizException.class, () -> service.list(1, 51, null));
        assertThrows(BizException.class, () -> service.list(1, 10, "a".repeat(81)));
        assertThrows(BizException.class, () -> service.members(-1L, 1, 10, null));
        verifyNoInteractions(classes, students);
    }
    @Test void administratorAndStudentCannotReadTeacherDataAtServiceBoundary() {
        for (String role : new String[]{"ADMIN", "STUDENT"}) {
            UserContext.set(new CurrentUser(1L, "other", role, "其他", 0L));
            assertEquals(403, assertThrows(BizException.class, () -> service.list(1, 10, null)).getCode());
        }
        verifyNoInteractions(classes, students);
    }
    @Test void anonymousCallCannotQueryData() {
        UserContext.clear();
        assertEquals(401, assertThrows(BizException.class, () -> service.list(1, 10, null)).getCode());
        verifyNoInteractions(classes, students);
    }
}
