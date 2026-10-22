package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.common.enums.Role;
import com.sms.dto.AdminUserCreateRequest;
import com.sms.entity.AuditLog;
import com.sms.entity.User;
import com.sms.mapper.AuditLogMapper;
import com.sms.mapper.UserMapper;
import com.sms.security.UserContext;
import com.sms.vo.UserVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class AdminUserService {
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();
    private final UserMapper users;
    private final AuditLogMapper auditLogs;
    private final ClassRelationGuard classRelations;

    public AdminUserService(UserMapper users, AuditLogMapper auditLogs, ClassRelationGuard classRelations) {
        this.users = users;
        this.auditLogs = auditLogs;
        this.classRelations = classRelations;
    }

    public Page<UserVO> list(int page, int size, String keyword, String role, Boolean enabled) {
        if (page < 1 || size < 1 || size > 50 || (keyword != null && keyword.length() > 50)) {
            throw badRequest("页码须大于 0，每页 1–50 条，搜索词最多 50 个字符");
        }
        if (StringUtils.hasText(role)) validateRole(role);
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<User>()
                .select(User::getId, User::getUsername, User::getRealName, User::getRole,
                        User::getStudentNo, User::getPhone, User::getEnabled, User::getCreatedAt)
                .eq(StringUtils.hasText(role), User::getRole, role)
                .eq(enabled != null, User::getEnabled, enabled)
                .orderByDesc(User::getId);
        if (StringUtils.hasText(keyword)) {
            String term = keyword.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            query.and(q -> q.like(User::getUsername, term).or().like(User::getRealName, term)
                    .or().like(User::getStudentNo, term));
        }
        Page<User> records = users.selectPage(new Page<>(page, size), query);
        Page<UserVO> result = new Page<>(records.getCurrent(), records.getSize(), records.getTotal());
        result.setRecords(records.getRecords().stream().map(UserVO::from).toList());
        return result;
    }

    @Transactional
    public UserVO create(AdminUserCreateRequest request) {
        lockAdministrators();
        validateRole(request.getRole());
        AccountPassword.validate(request.getPassword());
        String studentNo = normalize(request.getStudentNo());
        requireStudentNumber(request.getRole(), studentNo);
        String username = request.getUsername().trim();
        if (users.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0) {
            throw new BizException(ResultCode.USERNAME_EXISTS);
        }
        checkStudentNumber(studentNo, null);
        User user = new User();
        user.setUsername(username);
        user.setRealName(request.getRealName().trim());
        user.setRole(request.getRole());
        user.setStudentNo(studentNo);
        user.setPhone(normalize(request.getPhone()));
        user.setPassword(BCRYPT.encode(request.getPassword()));
        user.setCreatedAt(LocalDateTime.now());
        try {
            users.insert(user);
        } catch (DuplicateKeyException ex) {
            throw badRequest("用户名或学号已存在");
        }
        audit("创建账号", user, "角色=" + user.getRole());
        return UserVO.from(user);
    }

    @Transactional
    public UserVO setEnabled(Long id, boolean enabled) {
        List<Long> adminIds = lockAdministrators();
        User user = requireUser(id);
        if (Objects.equals(user.getEnabled(), enabled)) return UserVO.from(user);
        protectLastAdministrator(user, user.getRole(), enabled, adminIds);
        classRelations.beforeStatusChange(user, enabled);
        user.setEnabled(enabled);
        revokeSessions(user);
        users.updateById(user);
        audit(enabled ? "启用账号" : "停用账号", user, "既有登录已失效");
        return UserVO.from(user);
    }

    @Transactional
    public UserVO setRole(Long id, String role, String requestedStudentNo) {
        validateRole(role);
        List<Long> adminIds = lockAdministrators();
        User user = requireUser(id);
        // 保留已有学号及其历史关联；仅首次分配学生角色时补录学号。
        String studentNo = user.getStudentNo();
        if (studentNo == null && Role.STUDENT.name().equals(role)) studentNo = normalize(requestedStudentNo);
        requireStudentNumber(role, studentNo);
        checkStudentNumber(studentNo, id);
        if (Objects.equals(role, user.getRole()) && Objects.equals(studentNo, user.getStudentNo())) {
            return UserVO.from(user);
        }
        protectLastAdministrator(user, role, Boolean.TRUE.equals(user.getEnabled()), adminIds);
        classRelations.beforeRoleChange(user, role);
        String previousRole = user.getRole();
        user.setRole(role);
        user.setStudentNo(studentNo);
        revokeSessions(user);
        try {
            users.updateById(user);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ResultCode.STUDENT_NO_EXISTS);
        }
        audit("分配角色", user, previousRole + " → " + role + "；既有登录已失效");
        return UserVO.from(user);
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        AccountPassword.validate(password);
        lockAdministrators();
        User user = requireUser(id);
        user.setPassword(BCRYPT.encode(password));
        revokeSessions(user);
        users.updateById(user);
        audit("重置密码", user, "既有登录已失效");
    }

    private List<Long> lockAdministrators() {
        List<Long> ids = users.lockEnabledAdminIds();
        if (UserContext.getUserId() == null || !ids.contains(UserContext.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        return ids;
    }

    private User requireUser(Long id) {
        if (id == null || id < 1) throw badRequest("账号 ID 不正确");
        User user = users.selectForUpdate(id);
        if (user == null) throw new BizException(ResultCode.NOT_FOUND);
        return user;
    }

    private void protectLastAdministrator(User user, String role, boolean enabled, List<Long> ids) {
        if (Role.ADMIN.name().equals(user.getRole()) && Boolean.TRUE.equals(user.getEnabled())
                && (!enabled || !Role.ADMIN.name().equals(role)) && ids.size() <= 1) {
            throw badRequest("至少保留一个启用的管理员账号");
        }
    }

    private void checkStudentNumber(String number, Long exceptId) {
        if (number != null && users.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getStudentNo, number).ne(exceptId != null, User::getId, exceptId)) > 0) {
            throw new BizException(ResultCode.STUDENT_NO_EXISTS);
        }
    }

    private void requireStudentNumber(String role, String number) {
        if (Role.STUDENT.name().equals(role) && !StringUtils.hasText(number)) {
            throw badRequest("学生账号必须填写学号");
        }
    }

    private void validateRole(String role) {
        if (!List.of("STUDENT", "COUNSELOR", "ADMIN").contains(role == null ? "" : role)) {
            throw badRequest("角色只能为学生、教师或管理员");
        }
    }

    private void revokeSessions(User user) {
        user.setTokenVersion(Math.addExact(user.getTokenVersion(), 1L));
    }

    private void audit(String action, User user, String detail) {
        AuditLog log = new AuditLog();
        log.setUserId(UserContext.getUserId());
        log.setAction(action);
        log.setDetail("目标账号ID=" + user.getId() + "；" + detail);
        log.setCreatedAt(LocalDateTime.now());
        auditLogs.insert(log);
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private BizException badRequest(String message) {
        return new BizException(ResultCode.BAD_REQUEST.getCode(), message);
    }
}
