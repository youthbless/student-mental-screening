package com.sms.mapper;

import com.sms.vo.TeacherTaskStatisticsVO;
import org.apache.ibatis.annotations.*;
import java.util.Map;

@Mapper
public interface TeacherTaskStatisticsMapper {
    @Select("""
        SELECT t.id AS task_id,t.title AS task_title,c.class_name,t.deadline,
          (t.deadline <= CURRENT_TIMESTAMP) AS closed,
          (SELECT COUNT(*) FROM screening_task_student ts WHERE ts.task_id=t.id) AS published_count
        FROM screening_task t JOIN school_class c ON c.id=t.class_id
        WHERE t.id=#{taskId} AND c.teacher_id=#{teacherId}
        """)
    TeacherTaskStatisticsVO metadata(@Param("taskId") Long taskId,@Param("teacherId") Long teacherId);

    // 每名可见学生只产生一行。程度、关注方向和安全关注都读已保存的量表或报告字段；
    // 待办条数读已有 risk_record。先计数再汇总，避免 JOIN 多条预警放大人数。
    // 这些分布是已有记录的汇总，不是另一次独立测量。
    String STUDENT_ROWS = """
        SELECT p.id AS phq9_id,g.id AS gad7_id,p.severity AS phq9_severity,g.severity AS gad7_severity,
          a.focus_direction,a.safety_concern,
          CASE WHEN p.id IS NOT NULL AND g.id IS NOT NULL THEN 'COMPLETED'
               WHEN p.id IS NOT NULL OR g.id IS NOT NULL THEN 'IN_PROGRESS' ELSE 'NOT_STARTED' END AS completion,
          CASE WHEN a.id IS NULL THEN 'MISSING'
               WHEN a.rule_version IS NULL THEN 'LEGACY'
               WHEN a.rule_version &lt;&gt; #{ruleVersion} THEN 'UNSUPPORTED'
               WHEN (p.id IS NOT NULL AND (p.total_score IS NULL OR p.total_score NOT BETWEEN 0 AND 27
                 OR p.severity IS NULL OR p.severity NOT IN ('NONE','MILD','MODERATE','MODERATELY_SEVERE','SEVERE')))
                 OR (g.id IS NOT NULL AND (g.total_score IS NULL OR g.total_score NOT BETWEEN 0 AND 21
                 OR g.severity IS NULL OR g.severity NOT IN ('NONE','MILD','MODERATE','SEVERE')))
                 OR a.safety_concern IS NULL OR a.safety_concern NOT IN (0,1)
                 OR a.review_required IS NULL OR a.review_required NOT IN (0,1)
                 OR (a.safety_concern=1 AND (p.id IS NULL OR a.review_required=0))
                 OR (p.id IS NOT NULL AND g.id IS NOT NULL AND (a.focus_direction IS NULL
                   OR a.focus_direction NOT IN ('BELOW_CUTOFFS','DEPRESSION','ANXIETY','BOTH')))
                 OR ((p.id IS NULL OR g.id IS NULL) AND (a.focus_direction IS NULL OR a.focus_direction&lt;&gt;'INCOMPLETE'))
                 THEN 'INVALID' ELSE 'AVAILABLE' END AS basis,
          (SELECT COUNT(*) FROM risk_record r WHERE r.task_id=t.id AND r.user_id=ts.student_id
            AND r.batch_id=ts.batch_id AND r.status='PENDING') AS pending_count
        """ + TeacherTaskReadSql.SOURCES + TeacherTaskReadSql.CURRENT_SCOPE;

    @Select("<script>"+"""
        SELECT COUNT(*) AS visible,
          COALESCE(SUM(completion='NOT_STARTED'),0) AS not_started,
          COALESCE(SUM(completion='IN_PROGRESS'),0) AS in_progress,
          COALESCE(SUM(completion='COMPLETED'),0) AS completed,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE'),0) AS classifiable,
          COALESCE(SUM(completion='COMPLETED' AND basis&lt;&gt;'AVAILABLE'),0) AS unknown_completed,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND focus_direction='BELOW_CUTOFFS'),0) AS focus_below,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND focus_direction='DEPRESSION'),0) AS focus_depression,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND focus_direction='ANXIETY'),0) AS focus_anxiety,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND focus_direction='BOTH'),0) AS focus_both,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND phq9_severity='NONE'),0) AS phq9_none,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND phq9_severity='MILD'),0) AS phq9_mild,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND phq9_severity='MODERATE'),0) AS phq9_moderate,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND phq9_severity='MODERATELY_SEVERE'),0) AS phq9_moderately_severe,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND phq9_severity='SEVERE'),0) AS phq9_severe,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND gad7_severity='NONE'),0) AS gad7_none,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND gad7_severity='MILD'),0) AS gad7_mild,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND gad7_severity='MODERATE'),0) AS gad7_moderate,
          COALESCE(SUM(completion='COMPLETED' AND basis='AVAILABLE' AND gad7_severity='SEVERE'),0) AS gad7_severe,
          COALESCE(SUM(completion='COMPLETED' AND basis='LEGACY'),0) AS unknown_legacy,
          COALESCE(SUM(completion='COMPLETED' AND basis='UNSUPPORTED'),0) AS unknown_unsupported,
          COALESCE(SUM(completion='COMPLETED' AND basis='MISSING'),0) AS unknown_missing,
          COALESCE(SUM(completion='COMPLETED' AND basis='INVALID'),0) AS unknown_invalid,
          COALESCE(SUM(basis='AVAILABLE' AND phq9_id IS NOT NULL AND safety_concern=1),0) AS safety_flagged,
          COALESCE(SUM(basis='AVAILABLE' AND phq9_id IS NOT NULL AND safety_concern=0),0) AS safety_not_triggered,
          COALESCE(SUM(basis&lt;&gt;'AVAILABLE' OR phq9_id IS NULL),0) AS safety_unknown,
          COALESCE(SUM(pending_count),0) AS pending_records,
          COALESCE(SUM(pending_count&gt;0),0) AS pending_students
        FROM (
        """+STUDENT_ROWS+") visible_students</script>")
    Map<String,Object> aggregate(@Param("taskId") Long taskId,@Param("teacherId") Long teacherId,
            @Param("ruleVersion") String ruleVersion);
}
