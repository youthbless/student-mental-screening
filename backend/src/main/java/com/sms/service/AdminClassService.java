package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.dto.SchoolClassSaveRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.UserContext;
import com.sms.vo.ClassStudentVO;
import com.sms.vo.SchoolClassVO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
public class AdminClassService {
    private final SchoolClassMapper classes;
    private final ClassStudentMapper students;
    private final UserMapper users;
    private final AuditLogMapper auditLogs;

    public AdminClassService(SchoolClassMapper classes, ClassStudentMapper students,
                             UserMapper users, AuditLogMapper auditLogs) {
        this.classes = classes; this.students = students; this.users = users; this.auditLogs = auditLogs;
    }

    public Page<SchoolClassVO> list(int page, int size, String keyword) {
        validatePage(page, size);
        return classes.selectClassPage(new Page<>(page, size), searchTerm(keyword));
    }

    public Page<ClassStudentVO> members(Long classId, int page, int size, String keyword) {
        validatePage(page, size);
        validateId(classId);
        if (classes.selectById(classId) == null) throw new BizException(ResultCode.NOT_FOUND);
        return students.selectStudentPage(new Page<>(page, size), classId, searchTerm(keyword), false);
    }

    public Page<ClassStudentVO> candidates(int page, int size, String keyword) {
        validatePage(page, size);
        return students.selectStudentPage(new Page<>(page, size), null, searchTerm(keyword), true);
    }

    @Transactional
    public SchoolClass save(Long classId, SchoolClassSaveRequest request) {
        lockAdministrator();
        User teacher = lockedUser(request.getTeacherId());
        if (!"COUNSELOR".equals(teacher.getRole()) || !Boolean.TRUE.equals(teacher.getEnabled())) {
            throw new BizException(400, "负责教师必须是启用的教师账号");
        }
        SchoolClass group = classId == null ? new SchoolClass() : lockedClass(classId);
        String name = request.getClassName().trim();
        if (name.isEmpty() || name.length() > 80) throw new BizException(400, "班级名称须为 1–80 个字符");
        String before = classId == null ? null : group.getClassName() + "；教师ID=" + group.getTeacherId();
        if (classId != null && Objects.equals(name, group.getClassName())
                && Objects.equals(teacher.getId(), group.getTeacherId())) return group;
        group.setClassName(name);
        group.setTeacherId(teacher.getId());
        group.setUpdatedAt(LocalDateTime.now());
        try {
            if (classId == null) {
                group.setCreatedAt(group.getUpdatedAt());
                classes.insert(group);
            } else classes.updateById(group);
        } catch (DuplicateKeyException exception) {
            throw new BizException(400, "班级名称已存在");
        }
        audit(classId == null ? "创建班级" : "更新班级", group.getId(),
                (before == null ? "" : before + " → ") + name + "；教师ID=" + teacher.getId());
        return group;
    }

    @Transactional
    public void delete(Long classId) {
        lockAdministrator();
        SchoolClass group = lockedClass(classId);
        if (students.selectCount(new LambdaQueryWrapper<ClassStudent>().eq(ClassStudent::getClassId, classId)) > 0) {
            throw new BizException(400, "班级仍有学生，请先移班或移出学生，再删除空班级");
        }
        try { classes.deleteById(classId); }
        catch (DataIntegrityViolationException exception) {
            throw new BizException(400, "班级仍被其他业务引用，无法删除");
        }
        audit("删除空班级", classId, "班级名称=" + group.getClassName());
    }

    @Transactional
    public void assign(Long classId, Long studentId, Long expectedClassId) {
        lockAdministrator();
        User student = lockedUser(studentId);
        if (!"STUDENT".equals(student.getRole()) || !Boolean.TRUE.equals(student.getEnabled())) {
            throw new BizException(400, "只能分配启用的学生账号；停用学生可保留归属或从班级移出");
        }
        lockedClass(classId);
        ClassStudent membership = students.selectById(studentId);
        Long previousClassId = membership == null ? null : membership.getClassId();
        if (!Objects.equals(previousClassId, expectedClassId)) {
            throw new BizException(409, "学生归属已变化，请刷新列表后重试");
        }
        if (Objects.equals(previousClassId, classId)) return;
        if (membership == null) {
            membership = new ClassStudent(); membership.setStudentId(studentId);
            membership.setClassId(classId); membership.setAssignedAt(LocalDateTime.now());
            students.insert(membership);
        } else {
            membership.setClassId(classId); membership.setAssignedAt(LocalDateTime.now());
            students.updateById(membership);
        }
        audit(previousClassId == null ? "分配学生班级" : "学生移班", classId,
                "学生ID=" + studentId + "；原班级ID=" + previousClassId + "；现班级ID=" + classId);
    }

    @Transactional
    public void remove(Long classId, Long studentId) {
        lockAdministrator();
        lockedUser(studentId);
        lockedClass(classId);
        ClassStudent membership = students.selectById(studentId);
        if (membership == null || !Objects.equals(membership.getClassId(), classId)) {
            throw new BizException(409, "学生已不属于该班级，请刷新列表");
        }
        students.deleteById(studentId);
        audit("移出班级", classId, "学生ID=" + studentId);
    }

    private void lockAdministrator() {
        // 与 A01 使用同一锁入口，所有写入均先锁管理员，再锁账号和班级。
        var adminIds = users.lockEnabledAdminIds();
        if (UserContext.getUserId() == null || !adminIds.contains(UserContext.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
    }

    private User lockedUser(Long id) {
        validateId(id);
        User user = users.selectForUpdate(id);
        if (user == null) throw new BizException(ResultCode.NOT_FOUND);
        return user;
    }

    private SchoolClass lockedClass(Long id) {
        validateId(id);
        SchoolClass group = classes.selectForUpdate(id);
        if (group == null) throw new BizException(ResultCode.NOT_FOUND);
        return group;
    }

    private void audit(String action, Long classId, String detail) {
        AuditLog log = new AuditLog(); log.setUserId(UserContext.getUserId());
        log.setAction(action); log.setDetail("班级ID=" + classId + "；" + detail);
        log.setCreatedAt(LocalDateTime.now()); auditLogs.insert(log);
    }

    private String searchTerm(String keyword) {
        if (keyword != null && keyword.length() > 80) throw new BizException(400, "搜索词最多 80 个字符");
        return StringUtils.hasText(keyword) ? "%" + keyword.trim().replace("\\", "\\\\")
                .replace("%", "\\%").replace("_", "\\_") + "%" : null;
    }

    private void validatePage(int page, int size) {
        if (page < 1 || size < 1 || size > 50) throw new BizException(400, "页码须大于 0，每页 1–50 条");
    }

    private void validateId(Long id) {
        if (id == null || id < 1) throw new BizException(400, "账号或班级 ID 不正确");
    }
}
