package com.sms.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.vo.TeacherTaskResultVO;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TeacherTaskResultMapper {
    @Select("SELECT t.id FROM screening_task t JOIN school_class c ON c.id=t.class_id WHERE t.id=#{taskId} AND c.teacher_id=#{teacherId}")
    Long ownedTask(@Param("taskId") Long taskId, @Param("teacherId") Long teacherId);

    String SHARED = "(i.share_summary=1 AND cr.agreed=1 AND cr.version=#{consentVersion})";

    @Select("<script>" + """
        SELECT s.id AS student_id,s.real_name,s.student_no,s.enabled,c.id AS class_id,c.class_name,
          CASE WHEN p.id IS NOT NULL AND g.id IS NOT NULL THEN 'COMPLETED'
               WHEN p.id IS NOT NULL OR g.id IS NOT NULL THEN 'IN_PROGRESS' ELSE 'NOT_STARTED' END AS completion_status,
          p.total_score AS phq9_score,p.severity AS phq9_severity,p.created_at AS phq9_submitted_at,
          g.total_score AS gad7_score,g.severity AS gad7_severity,g.created_at AS gad7_submitted_at,
          CASE WHEN p.id IS NOT NULL AND g.id IS NOT NULL THEN GREATEST(p.created_at,g.created_at) END AS completed_at,
          CASE WHEN p.id IS NOT NULL AND g.id IS NOT NULL THEN
                 CASE WHEN a.other_scale_record_id IS NOT NULL THEN a.focus_direction END
               WHEN p.id IS NOT NULL OR g.id IS NOT NULL THEN 'INCOMPLETE' END AS focus_direction,
          CASE WHEN a.rule_version IS NOT NULL AND p.id IS NOT NULL THEN a.safety_concern END AS safety_concern,
          CASE WHEN a.rule_version IS NOT NULL THEN a.review_required END AS review_required,a.rule_version,
        """ + "COALESCE(" + SHARED + ",0) AS summary_shared, CASE WHEN " + SHARED +
        " THEN i.duration END AS duration, CASE WHEN " + SHARED + " THEN i.impact END AS impact " + """
        """ + TeacherTaskReadSql.SOURCES + """
        LEFT JOIN screening_intake i ON i.batch_id=ts.batch_id AND i.user_id=s.id AND i.task_id=t.id
        LEFT JOIN consent_record cr ON cr.id=(SELECT MAX(cr1.id) FROM consent_record cr1 WHERE cr1.user_id=s.id)
        """ + TeacherTaskReadSql.CURRENT_SCOPE + """
        <if test="keyword != null">AND (s.real_name LIKE #{keyword} OR s.student_no LIKE #{keyword})</if>
        ORDER BY s.id
        </script>
        """)
    Page<TeacherTaskResultVO> results(Page<TeacherTaskResultVO> page, @Param("taskId") Long taskId,
            @Param("teacherId") Long teacherId, @Param("keyword") String keyword,
            @Param("consentVersion") String consentVersion);
}
