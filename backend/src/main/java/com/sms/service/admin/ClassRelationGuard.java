package com.sms.service.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.enums.Role;
import com.sms.entity.SchoolClass;
import com.sms.entity.User;
import com.sms.mapper.ClassStudentMapper;
import com.sms.mapper.SchoolClassMapper;
import org.springframework.stereotype.Component;

@Component
public class ClassRelationGuard {
    private final SchoolClassMapper classes;
    private final ClassStudentMapper students;

    public ClassRelationGuard(SchoolClassMapper classes, ClassStudentMapper students) {
        this.classes = classes;
        this.students = students;
    }

    public void beforeStatusChange(User user, boolean enabled) {
        if (!enabled && Role.COUNSELOR.matches(user.getRole())) requireNoResponsibleClass(user.getId());
    }

    public void beforeRoleChange(User user, String role) {
        if (Role.COUNSELOR.matches(user.getRole()) && !Role.COUNSELOR.matches(role)) requireNoResponsibleClass(user.getId());
        if (Role.STUDENT.matches(user.getRole()) && !Role.STUDENT.matches(role) && students.selectById(user.getId()) != null) {
            throw new BizException(400, "该学生仍属于班级，请先在班级管理中移出，再变更角色");
        }
    }

    private void requireNoResponsibleClass(Long teacherId) {
        if (classes.selectCount(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getTeacherId, teacherId)) > 0) {
            throw new BizException(400, "该教师仍负责班级，请先改派负责教师，再停用或变更角色");
        }
    }
}
