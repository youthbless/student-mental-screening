package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sms.common.enums.RiskLevel;
import com.sms.common.enums.Role;
import com.sms.entity.Assessment;
import com.sms.entity.RiskRecord;
import com.sms.entity.ScaleRecord;
import com.sms.entity.User;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.RiskRecordMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.mapper.UserMapper;
import org.springframework.stereotype.Service;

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

    public DashboardService(AssessmentMapper assessmentMapper,
                            ScaleRecordMapper scaleRecordMapper,
                            RiskRecordMapper riskRecordMapper,
                            UserMapper userMapper) {
        this.assessmentMapper = assessmentMapper;
        this.scaleRecordMapper = scaleRecordMapper;
        this.riskRecordMapper = riskRecordMapper;
        this.userMapper = userMapper;
    }

    public Map<String, Object> overview() {
        Map<String, Object> result = new HashMap<>();
        result.put("riskDistribution", riskDistribution());
        result.put("scaleStats", scaleStats());
        result.put("trend", trend());
        result.put("pendingRiskCount", pendingRiskCount());
        result.put("studentCount", studentCount());
        result.put("assessmentCount", assessmentCount());
        return result;
    }

    private List<Map<String, Object>> riskDistribution() {
        QueryWrapper<Assessment> qw = new QueryWrapper<>();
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

    private List<Map<String, Object>> scaleStats() {
        QueryWrapper<ScaleRecord> qw = new QueryWrapper<>();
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

    private List<Map<String, Object>> trend() {
        LocalDateTime start = LocalDate.now().minusDays(6).atStartOfDay();
        QueryWrapper<Assessment> qw = new QueryWrapper<>();
        qw.select("DATE_FORMAT(created_at, '%Y-%m-%d') AS date", "COUNT(*) AS cnt")
                .ge("created_at", start)
                .groupBy("DATE_FORMAT(created_at, '%Y-%m-%d')")
                .orderByAsc("date");
        List<Map<String, Object>> rows = assessmentMapper.selectMaps(qw);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> m = new HashMap<>();
            m.put("date", row.get("date"));
            m.put("count", row.get("cnt"));
            result.add(m);
        }
        return result;
    }

    private long pendingRiskCount() {
        Long c = riskRecordMapper.selectCount(new LambdaQueryWrapper<RiskRecord>()
                .eq(RiskRecord::getStatus, "PENDING"));
        return c == null ? 0 : c;
    }

    private long studentCount() {
        Long c = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getRole, Role.STUDENT.name()));
        return c == null ? 0 : c;
    }

    private long assessmentCount() {
        Long c = assessmentMapper.selectCount(new LambdaQueryWrapper<>());
        return c == null ? 0 : c;
    }
}
