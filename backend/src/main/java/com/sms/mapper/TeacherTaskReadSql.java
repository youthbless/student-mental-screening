package com.sms.mapper;

/** T03/T06 共用当前学生范围和完整来源集合，不读取报告正文或补充信息。 */
final class TeacherTaskReadSql {
    private TeacherTaskReadSql() {}
    static final String SOURCES = """
        FROM screening_task t JOIN school_class tc ON tc.id=t.class_id
        JOIN screening_task_student ts ON ts.task_id=t.id
        JOIN sys_user s ON s.id=ts.student_id
        JOIN class_student cs ON cs.student_id=s.id JOIN school_class c ON c.id=cs.class_id
        LEFT JOIN scale_record p ON p.user_id=ts.student_id AND p.batch_id=ts.batch_id AND p.scale_type='PHQ9'
        LEFT JOIN scale_record g ON g.user_id=ts.student_id AND g.batch_id=ts.batch_id AND g.scale_type='GAD7'
        LEFT JOIN assessment a ON a.id=(
          SELECT a1.id FROM assessment a1 WHERE a1.user_id=ts.student_id AND (
            (p.id IS NOT NULL AND g.id IS NOT NULL AND
              ((a1.scale_record_id=p.id AND a1.other_scale_record_id=g.id) OR
               (a1.scale_record_id=g.id AND a1.other_scale_record_id=p.id))) OR
            (g.id IS NULL AND a1.scale_record_id=p.id AND a1.other_scale_record_id IS NULL) OR
            (p.id IS NULL AND a1.scale_record_id=g.id AND a1.other_scale_record_id IS NULL)
          ) ORDER BY a1.id DESC LIMIT 1
        )
        """;
    static final String CURRENT_SCOPE = """
        WHERE t.id=#{taskId} AND tc.teacher_id=#{teacherId} AND c.teacher_id=#{teacherId} AND s.role='STUDENT'
        """;
}
