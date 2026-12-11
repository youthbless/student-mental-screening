package com.sms.service.teacher;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.common.enums.Role;
import com.sms.security.UserContext;
import org.springframework.stereotype.Component;

@Component
public class TeacherDataScope {
    public Long teacherId() {
        var user = UserContext.get();
        if (user == null) throw new BizException(ResultCode.UNAUTHORIZED);
        if (!Role.COUNSELOR.matches(user.getRole())) throw new BizException(ResultCode.FORBIDDEN);
        return user.getUserId();
    }

    /** column 仅由服务内的固定表名和字段传入；教师 ID 始终使用绑定参数。 */
    public <T> QueryWrapper<T> students(QueryWrapper<T> query, String column, Long teacherId) {
        return query.apply("EXISTS (SELECT 1 FROM class_student scope_cs "
                + "JOIN school_class scope_c ON scope_c.id=scope_cs.class_id "
                + "JOIN sys_user scope_u ON scope_u.id=scope_cs.student_id "
                + "WHERE scope_cs.student_id=" + column
                + " AND scope_c.teacher_id={0} AND scope_u.role='STUDENT')", teacherId);
    }
}
