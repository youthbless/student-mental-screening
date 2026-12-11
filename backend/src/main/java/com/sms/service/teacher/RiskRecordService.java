package com.sms.service.teacher;

import com.sms.service.shared.AuditLogWriter;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sms.common.BizException;
import com.sms.common.enums.RiskRecordStatus;
import com.sms.common.enums.Role;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.mapper.projection.RiskEvidenceRow;
import com.sms.dto.ReviewRequest;
import com.sms.utils.PageParams;
import com.sms.common.ResultCode;
import com.sms.utils.SqlLike;
import com.sms.entity.RiskRecord;
import com.sms.mapper.*;
import com.sms.vo.RiskRecordVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
public class RiskRecordService {
    private final RiskRecordMapper risks;
    private final UserMapper users;
    private final SchoolClassMapper classes;
    private final ClassStudentMapper students;
    private final AuditLogWriter logs;
    private final TeacherDataScope scope;

    public RiskRecordService(RiskRecordMapper risks, UserMapper users, SchoolClassMapper classes,
            ClassStudentMapper students, AuditLogWriter logs, TeacherDataScope scope) {
        this.risks = risks; this.users = users; this.classes = classes;
        this.students = students; this.logs = logs; this.scope = scope;
    }

    @Transactional(readOnly=true)
    public List<RiskRecordVO> list(String status) {
        Long teacherId = scope.teacherId();
        return risks.selectTeacherList(teacherId,name(filterStatus(status))).stream().map(TeacherAlertViewFactory::create).toList();
    }

    private RiskRecordStatus filterStatus(String status) {
        if (!StringUtils.hasText(status)) return null;
        RiskRecordStatus filter = RiskRecordStatus.parse(status.trim());
        if (filter == null) {
            throw new BizException(400, "审核状态不正确");
        }
        return filter;
    }

    /** Mapper 的查询条件仍按字符串绑定，这里只把枚举转成它在数据库中的名称。 */
    private String name(RiskRecordStatus status) {
        return status == null ? null : status.name();
    }

    @Transactional(readOnly=true)
    public Page<RiskRecordVO> page(int page,int size,String status,Long taskId,String keyword) {
        Long teacherId=scope.teacherId(); String filter=name(filterStatus(status));
        PageParams.validate(page, size);
        if (taskId!=null && taskId<1) throw new BizException(400,"任务 ID 不正确");
        if (keyword!=null && keyword.length()>80) throw new BizException(400,"搜索词最多 80 个字符");
        String term = SqlLike.contains(keyword);
        Page<RiskEvidenceRow> query=new Page<>(page,size);query.setOptimizeCountSql(false);
        var result=risks.selectTeacherPage(query,teacherId,filter,taskId,term);
        var visible=new Page<RiskRecordVO>(result.getCurrent(),result.getSize(),result.getTotal());
        visible.setRecords(result.getRecords().stream().map(TeacherAlertViewFactory::create).toList());
        return visible;
    }

    @Transactional(readOnly=true)
    public RiskRecordVO evidence(Long id) {
        Long teacherId=scope.teacherId();
        if (id==null || id<1) throw new BizException(400,"预警 ID 不正确");
        var row=risks.selectTeacherEvidence(teacherId,id);
        if (row==null) throw new BizException(ResultCode.NOT_FOUND);
        return TeacherAlertViewFactory.create(row);
    }

    @Transactional
    public void review(Long id, ReviewRequest request) {
        Long teacherId = scope.teacherId();
        if (id == null || id < 1) throw new BizException(400, "预警 ID 不正确");
        if (request == null || request.getExpectedVersion() == null || request.getExpectedVersion() < 0)
            throw new BizException(400, "请重新打开复核窗口读取当前依据");
        String suggestion=request.getReviewSuggestion(), remark=request.getReviewRemark();
        if (suggestion==null || !List.of("NEEDS_VERIFICATION","CAMPUS_ASSESSMENT","MEDICAL_ASSESSMENT","SUPPORT_PROVIDED").contains(suggestion))
            throw new BizException(400, "请选择有效的处理建议");
        if (!StringUtils.hasText(remark) || remark.length()>500)
            throw new BizException(400, "核实说明必填，最多 500 个字符");
        RiskRecord risk = risks.selectOne(scope.students(new QueryWrapper<RiskRecord>()
                .select("id", "user_id")
                .eq("risk_record.id", id), "risk_record.user_id", teacherId));
        if (risk == null) throw new BizException(ResultCode.NOT_FOUND);

        // 与 A02 同样先锁目标学生再锁班级；移班、改派必须在审核写入前或后完整发生。
        var student = users.selectForUpdate(risk.getUserId());
        var membership = students.selectForUpdate(risk.getUserId());
        if (student == null || !Role.STUDENT.matches(student.getRole()) || membership == null) {
            throw new BizException(ResultCode.NOT_FOUND);
        }
        var group = classes.selectForUpdate(membership.getClassId());
        if (group == null || !Objects.equals(group.getTeacherId(), teacherId)) {
            throw new BizException(ResultCode.NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        RiskRecordStatus status="NEEDS_VERIFICATION".equals(suggestion)?RiskRecordStatus.PENDING:RiskRecordStatus.REVIEWED;
        if (risks.reviewForTeacher(id, teacherId, request.getExpectedVersion(),status.name(),suggestion,remark.trim(),now) != 1) {
            throw new BizException(409, "预警依据或处理记录已变化，请重新查看当前依据后再提交");
        }
        logs.write(teacherId, status==RiskRecordStatus.PENDING?"保存待核实记录":"风险审核",
                "预警ID=" + id + "；学生ID=" + risk.getUserId() + "；班级ID=" + group.getId()
                        + "；版本=" + (request.getExpectedVersion()+1), now);
    }
}
