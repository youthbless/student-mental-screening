package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sms.entity.RiskRecord;
import com.sms.mapper.projection.RiskEvidenceRow;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RiskRecordMapper extends BaseMapper<RiskRecord> {
    String EVIDENCE_QUERY="""
        SELECT r.id, r.user_id, s.real_name, s.student_no, c.id AS class_id, c.class_name,
               r.level, r.task_id, r.rule_version, r.status, r.review_remark, r.created_at, r.reviewed_at,
               r.review_suggestion,r.review_version,r.review_updated_at,
               (r.review_basis_version IS NOT NULL AND r.review_basis_version &lt;&gt; r.review_version) AS review_evidence_changed,
               reviewer.real_name AS reviewer_name,t.title AS task_title,
               a.rule_version AS assessment_rule_version,a.created_at AS evidence_created_at,
               CASE WHEN a.id IS NOT NULL AND ts.batch_id IS NOT NULL AND x.id IS NOT NULL
                 AND x.user_id=r.user_id AND x.batch_id=r.batch_id AND x.scale_type IN ('PHQ9','GAD7')
                 AND x.total_score BETWEEN 0 AND (CASE WHEN x.scale_type='PHQ9' THEN 27 ELSE 21 END)
                 AND (a.other_scale_record_id IS NULL OR
                   (y.id IS NOT NULL AND y.user_id=r.user_id AND y.batch_id=r.batch_id
                    AND y.scale_type IN ('PHQ9','GAD7') AND y.scale_type &lt;&gt; x.scale_type
                    AND y.total_score BETWEEN 0 AND (CASE WHEN y.scale_type='PHQ9' THEN 27 ELSE 21 END)))
                 THEN 1 ELSE 0 END AS source_valid,
               CASE WHEN x.scale_type='PHQ9' THEN x.total_score WHEN y.scale_type='PHQ9' THEN y.total_score END AS phq9_score,
               CASE WHEN x.scale_type='PHQ9' THEN x.severity WHEN y.scale_type='PHQ9' THEN y.severity END AS phq9_severity,
               CASE WHEN x.scale_type='PHQ9' THEN x.questionnaire_version WHEN y.scale_type='PHQ9' THEN y.questionnaire_version END AS phq9_questionnaire_version,
               CASE WHEN x.scale_type='PHQ9' THEN x.created_at WHEN y.scale_type='PHQ9' THEN y.created_at END AS phq9_submitted_at,
               CASE WHEN x.scale_type='GAD7' THEN x.total_score WHEN y.scale_type='GAD7' THEN y.total_score END AS gad7_score,
               CASE WHEN x.scale_type='GAD7' THEN x.severity WHEN y.scale_type='GAD7' THEN y.severity END AS gad7_severity,
               CASE WHEN x.scale_type='GAD7' THEN x.questionnaire_version WHEN y.scale_type='GAD7' THEN y.questionnaire_version END AS gad7_questionnaire_version,
               CASE WHEN x.scale_type='GAD7' THEN x.created_at WHEN y.scale_type='GAD7' THEN y.created_at END AS gad7_submitted_at,
               a.safety_concern,a.review_required
        FROM risk_record r JOIN class_student cs ON cs.student_id=r.user_id
        JOIN school_class c ON c.id=cs.class_id JOIN sys_user s ON s.id=r.user_id
        LEFT JOIN sys_user reviewer ON reviewer.id=r.reviewer_id
        LEFT JOIN screening_task_student ts ON ts.task_id=r.task_id AND ts.student_id=r.user_id AND ts.batch_id=r.batch_id
        LEFT JOIN screening_task t ON t.id=ts.task_id
        LEFT JOIN assessment a ON a.id=r.assessment_id AND a.user_id=r.user_id
        LEFT JOIN scale_record x ON x.id=a.scale_record_id AND x.user_id=r.user_id AND x.batch_id=r.batch_id
        LEFT JOIN scale_record y ON y.id=a.other_scale_record_id AND y.user_id=r.user_id AND y.batch_id=r.batch_id
        WHERE c.teacher_id=#{teacherId} AND s.role='STUDENT'
        """;

    String FILTERS="""
        <if test="status != null">AND r.status=#{status}</if>
        """;
    @Select("<script>"+EVIDENCE_QUERY+FILTERS+"""
        ORDER BY r.created_at DESC, r.id DESC
        </script>
        """)
    List<RiskEvidenceRow> selectTeacherList(@Param("teacherId") Long teacherId, @Param("status") String status);

    @Select("<script>"+EVIDENCE_QUERY+FILTERS+"""
        <if test="taskId != null">AND r.task_id=#{taskId}</if>
        <if test="keyword != null">AND (s.real_name LIKE #{keyword} OR s.student_no LIKE #{keyword})</if>
        ORDER BY r.created_at DESC,r.id DESC
        </script>
        """)
    Page<RiskEvidenceRow> selectTeacherPage(Page<RiskEvidenceRow> page,@Param("teacherId") Long teacherId,
            @Param("status") String status,@Param("taskId") Long taskId,@Param("keyword") String keyword);

    @Select("<script>"+EVIDENCE_QUERY+" AND r.id=#{id}</script>")
    RiskEvidenceRow selectTeacherEvidence(@Param("teacherId") Long teacherId,@Param("id") Long id);

    @Update("""
        UPDATE risk_record SET status=#{status}, reviewer_id=#{teacherId},
          review_suggestion=#{suggestion}, review_remark=#{remark}, review_updated_at=#{now},
          reviewed_at=CASE WHEN #{status}='REVIEWED' THEN #{now} ELSE NULL END,
          review_basis_version=#{expectedVersion}+1, review_version=review_version+1
        WHERE id=#{id} AND status='PENDING' AND review_version=#{expectedVersion} AND EXISTS (
          SELECT 1 FROM class_student cs JOIN school_class c ON c.id=cs.class_id
          JOIN sys_user s ON s.id=cs.student_id
          WHERE cs.student_id=risk_record.user_id AND c.teacher_id=#{teacherId} AND s.role='STUDENT')
        """)
    int reviewForTeacher(@Param("id") Long id, @Param("teacherId") Long teacherId,
            @Param("expectedVersion") Long expectedVersion, @Param("status") String status,
            @Param("suggestion") String suggestion, @Param("remark") String remark, @Param("now") LocalDateTime now);
}
