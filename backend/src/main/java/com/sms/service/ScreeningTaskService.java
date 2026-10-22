package com.sms.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.*;
import com.sms.dto.ScreeningTaskPublishRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.vo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.Objects;

@Service
public class ScreeningTaskService {
    private final ScreeningTaskMapper tasks;
    private final SchoolClassMapper classes;
    private final UserMapper users;
    private final AuditLogMapper audits;
    private final TeacherDataScope scope;

    public ScreeningTaskService(ScreeningTaskMapper tasks, SchoolClassMapper classes, UserMapper users,
                                AuditLogMapper audits, TeacherDataScope scope) {
        this.tasks=tasks; this.classes=classes; this.users=users; this.audits=audits; this.scope=scope;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long publish(ScreeningTaskPublishRequest req) {
        Long teacherId = scope.teacherId();
        if (req.getClassId()==null || req.getClassId()<1 || req.getTitle()==null
                || req.getTitle().isBlank() || req.getTitle().length()>80 || req.getDeadline()==null)
            throw new BizException(400, "请填写班级、80 字以内的任务名称和截止时间");
        // 与账号和班级维护使用相同的锁顺序，确保名单快照与移班、改派串行。
        if (users.lockEnabledAdminIds().isEmpty()) throw new BizException(409, "系统缺少可用管理员");
        User teacher = users.selectForUpdate(teacherId);
        if (teacher==null || !"COUNSELOR".equals(teacher.getRole()) || !Boolean.TRUE.equals(teacher.getEnabled()))
            throw new BizException(ResultCode.FORBIDDEN);
        SchoolClass group = classes.selectForUpdate(req.getClassId());
        if (group==null || !Objects.equals(group.getTeacherId(),teacherId)) throw new BizException(ResultCode.NOT_FOUND);
        var now = tasks.databaseNow();
        if (!req.getDeadline().isAfter(now)) throw new BizException(400, "截止时间必须晚于服务器当前时间");
        ScreeningTask task = new ScreeningTask();
        task.setClassId(group.getId()); task.setPublisherId(teacherId); task.setTitle(req.getTitle().trim());
        task.setDeadline(req.getDeadline()); task.setCreatedAt(now); tasks.insert(task);
        int count = tasks.snapshot(task.getId(),group.getId());
        if (count==0) throw new BizException(400, "班级没有学生，无法发布任务");
        AuditLog log = new AuditLog(); log.setUserId(teacherId); log.setAction("发布筛查任务");
        log.setDetail("任务ID="+task.getId()+"；班级ID="+group.getId()+"；名单人数="+count);
        log.setCreatedAt(now); audits.insert(log);
        return task.getId();
    }

    public Page<ScreeningTaskVO> teacherList(int page,int size,Long classId) {
        Long teacherId=scope.teacherId(); validatePage(page,size);
        if (classId!=null && classId<1) throw new BizException(400,"班级 ID 不正确");
        return tasks.teacherPage(new Page<>(page,size),teacherId,classId);
    }

    public Page<StudentTaskVO> studentList(Long studentId,int page,int size) {
        validatePage(page,size); return tasks.studentPage(new Page<>(page,size),studentId);
    }

    public StudentTaskVO studentTask(Long studentId,Long taskId) {
        if (taskId==null || taskId<1) throw new BizException(400,"任务 ID 不正确");
        StudentTaskVO task=tasks.studentTask(studentId,taskId);
        if (task==null) throw new BizException(ResultCode.NOT_FOUND);
        return task;
    }

    public StudentTaskVO requireAssigned(Long studentId,String batchId) {
        StudentTaskVO task=tasks.assignedBatch(studentId,batchId);
        if (task==null) throw new BizException(ResultCode.NOT_FOUND);
        return task;
    }

    public void requireOpen(Long studentId,String batchId) {
        StudentTaskVO task=requireAssigned(studentId,batchId);
        if (!task.getDeadline().isAfter(tasks.databaseNow())) throw new BizException(409,"任务已截止，不能继续提交");
    }

    private void validatePage(int page,int size) {
        if (page<1 || size<1 || size>50) throw new BizException(400,"页码须大于 0，每页 1–50 条");
    }
}
