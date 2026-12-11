package com.sms.service.teacher;

import com.sms.service.shared.RiskEngine;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.mapper.TeacherTaskStatisticsMapper;
import com.sms.vo.TeacherTaskStatisticsVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class TeacherTaskStatisticsService {
    private final TeacherTaskStatisticsMapper mapper;
    private final TeacherDataScope scope;
    public TeacherTaskStatisticsService(TeacherTaskStatisticsMapper mapper,TeacherDataScope scope) {
        this.mapper=mapper;this.scope=scope;
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public TeacherTaskStatisticsVO statistics(Long taskId) {
        Long teacherId=scope.teacherId();
        if (taskId==null || taskId<1) throw new BizException(400,"任务 ID 不正确");
        var vo=mapper.metadata(taskId,teacherId);
        if (vo==null) throw new BizException(ResultCode.NOT_FOUND);
        Map<String,Object> row=mapper.aggregate(taskId,teacherId,RiskEngine.VERSION);
        vo.setVisibleCount(count(row,"visible"));vo.setNotStartedCount(count(row,"not_started"));
        vo.setInProgressCount(count(row,"in_progress"));vo.setCompletedCount(count(row,"completed"));
        vo.setClassifiableCount(count(row,"classifiable"));vo.setUnknownCompletedCount(count(row,"unknown_completed"));
        vo.setFocusCounts(buckets(row,"focus_","BELOW_CUTOFFS","below","DEPRESSION","depression","ANXIETY","anxiety","BOTH","both"));
        vo.setPhq9SeverityCounts(buckets(row,"phq9_","NONE","none","MILD","mild","MODERATE","moderate","MODERATELY_SEVERE","moderately_severe","SEVERE","severe"));
        vo.setGad7SeverityCounts(buckets(row,"gad7_","NONE","none","MILD","mild","MODERATE","moderate","SEVERE","severe"));
        vo.setUnclassifiedCounts(buckets(row,"unknown_","LEGACY","legacy","UNSUPPORTED","unsupported","MISSING","missing","INVALID","invalid"));
        vo.setSafetyCounts(buckets(row,"safety_","FLAGGED","flagged","NOT_TRIGGERED","not_triggered","UNKNOWN","unknown"));
        vo.setPendingRecordCount(count(row,"pending_records"));vo.setPendingStudentCount(count(row,"pending_students"));
        vo.setRuleVersion(RiskEngine.VERSION);vo.setGeneratedAt(LocalDateTime.now());return vo;
    }
    private long count(Map<String,Object> row,String key) {return ((Number)row.get(key)).longValue();}
    private Map<String,Long> buckets(Map<String,Object> row,String prefix,String... keys) {
        var result=new LinkedHashMap<String,Long>();
        for(int i=0;i<keys.length;i+=2) result.put(keys[i],count(row,prefix+keys[i+1]));
        return result;
    }
}
