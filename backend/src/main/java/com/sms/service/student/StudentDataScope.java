package com.sms.service.student;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.common.enums.Role;
import com.sms.entity.User;
import com.sms.mapper.UserMapper;
import org.springframework.stereotype.Component;

/** 学生写操作的统一入口：量表提交和初筛补充信息都先锁住学生账号，同一学生的提交因此串行。 */
@Component
public class StudentDataScope {
    private final UserMapper users;

    public StudentDataScope(UserMapper users) {
        this.users = users;
    }

    /** 锁定学生账号并确认它仍是启用的学生；调用方须在释放行锁前完成后续校验与写入。 */
    public User lockStudent(Long userId) {
        User user = users.selectForUpdate(userId);
        if (user == null) throw new BizException(ResultCode.UNAUTHORIZED);
        if (!Role.STUDENT.matches(user.getRole()) || !Boolean.TRUE.equals(user.getEnabled()))
            throw new BizException(ResultCode.FORBIDDEN);
        return user;
    }
}
