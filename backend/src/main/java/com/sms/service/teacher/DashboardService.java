package com.sms.service.teacher;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sms.common.enums.RiskLevel;
import com.sms.common.enums.RiskRecordStatus;
import com.sms.entity.Assessment;
import com.sms.entity.RiskRecord;
import com.sms.entity.ScaleRecord;
import com.sms.entity.User;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.RiskRecordMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final AssessmentMapper assessmentMapper;
    private final ScaleRecordMapper scaleRecordMapper;
    private final RiskRecordMapper riskRecordMapper;
    private final UserMapper userMapper;
    private final TeacherDataScope scope;

    public DashboardService(AssessmentMapper assessmentMapper,
                            ScaleRecordMapper scaleRecordMapper,
                            RiskRecordMapper riskRecordMapper,
                            UserMapper userMapper, TeacherDataScope scope) {
        this.assessmentMapper = assessmentMapper;
        this.scaleRecordMapper = scaleRecordMapper;
        this.riskRecordMapper = riskRecordMapper;
        this.userMapper = userMapper;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        Long teacherId = scope.teacherId();
        Map<String, Object> result = new HashMap<>();
        result.put("riskDistribution", riskDistribution(teacherId));
        result.put("scaleStats", scaleStats(teacherId));
        result.put("trend", trend(teacherId));
        result.put("pendingRiskCount", pendingRiskCount(teacherId));
        result.put("studentCount", studentCount(teacherId));
        result.put("assessmentCount", assessmentCount(teacherId));
        return result;
    }

    private List<Map<String, Object>> riskDistribution(Long teacherId) {
        QueryWrapper<Assessment> qw = scope.students(new QueryWrapper<>(), "assessment.user_id", teacherId);
        // 饼图只计数 rule_version 为空的旧报告行（绿/黄/红）。这是已有记录的汇总，不是新的样本。
        // 不混入现行预警（SAFETY/REVIEW），也不代替 T06 对已保存症状程度的汇总。
        qw.isNull("rule_version");
        qw.select("risk_level AS level", "COUNT(*) AS cnt").groupBy("risk_level");
        List<Map<String, Object>> rows = assessmentMapper.selectMaps(qw);

        Map<String, Long> counts = new HashMap<>();
        for (RiskLevel lv : RiskLevel.values()) {
            counts.put(lv.name(), 0L);
        }
        for (Map<String, Object> row : rows) {
            Object key = row.get("level");
            Object value = row.get("cnt");
            if (key != null) {
                counts.put(String.valueOf(key), ((Number) value).longValue());
            }
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (RiskLevel lv : RiskLevel.values()) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", lv.getLabel());
            m.put("value", counts.get(lv.name()));
            result.add(m);
        }
        return result;
    }

    private List<Map<String, Object>> scaleStats(Long teacherId) {
        QueryWrapper<ScaleRecord> qw = scope.students(new QueryWrapper<>(), "scale_record.user_id", teacherId);
        qw.select("scale_type AS scaleType", "AVG(total_score) AS avgScore", "COUNT(*) AS cnt")
                .groupBy("scale_type");
        List<Map<String, Object>> rows = scaleRecordMapper.selectMaps(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> m = new HashMap<>();
            m.put("scaleType", row.get("scaleType"));
            m.put("avgScore", row.get("avgScore"));
            m.put("count", row.get("cnt"));
            result.add(m);
        }
        return result;
    }

    private List<Map<String, Object>> trend(Long teacherId) {
        LocalDateTime start = LocalDate.now().minusDays(6).atStartOfDay();
        QueryWrapper<Assessment> qw = scope.students(new QueryWrapper<>(), "assessment.user_id", teacherId);
        qw.select("DATE_FORMAT(created_at, '%Y-%m-%d') AS date", "COUNT(*) AS cnt")
                .ge("created_at", start)
                .groupBy("DATE_FORMAT(created_at, '%Y-%m-%d')")
                .orderByAsc("date");
        List<Map<String, Object>> rows = assessmentMapper.selectMaps(qw);
        Map<String, Long> counts = new HashMap<>();
        for (Map<String, Object> row : rows) {
            counts.put(String.valueOf(row.get("date")), ((Number) row.get("cnt")).longValue());
        }
        // 固定返回最近 7 天；没有记录的日期补 0，避免折线把不相邻的日期连成连续趋势。
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String date = LocalDate.now().minusDays(i).toString();
            Map<String, Object> m = new HashMap<>();
            m.put("date", date);
            m.put("count", counts.getOrDefault(date, 0L));
            result.add(m);
        }
        return result;
    }

    private long pendingRiskCount(Long teacherId) {
        Long c = riskRecordMapper.selectCount(scope.students(new QueryWrapper<RiskRecord>(), "risk_record.user_id", teacherId)
                .eq("status", RiskRecordStatus.PENDING.name()));
        return c == null ? 0 : c;
    }

    private long studentCount(Long teacherId) {
        Long c = userMapper.selectCount(scope.students(new QueryWrapper<User>(), "sys_user.id", teacherId));
        return c == null ? 0 : c;
    }

    private long assessmentCount(Long teacherId) {
        Long c = assessmentMapper.selectCount(scope.students(new QueryWrapper<Assessment>(), "assessment.user_id", teacherId));
        return c == null ? 0 : c;
    }
}
