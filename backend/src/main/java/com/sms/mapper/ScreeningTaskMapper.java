package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.entity.ScreeningTask;
import com.sms.vo.ScreeningTaskVO;
import com.sms.vo.StudentTaskVO;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ScreeningTaskMapper extends BaseMapper<ScreeningTask> {
    @Insert("""
        INSERT INTO screening_task_student(task_id, student_id, batch_id)
        SELECT #{taskId}, cs.student_id, UUID() FROM class_student cs
        JOIN sys_user u ON u.id=cs.student_id
        WHERE cs.class_id=#{classId} AND u.role='STUDENT'
        """)
    int snapshot(@Param("taskId") Long taskId, @Param("classId") Long classId);

    String TEACHER_QUERY = """
        SELECT t.id,t.class_id,c.class_name,t.title,t.deadline,t.created_at,
          (t.deadline &lt;= CURRENT_TIMESTAMP) AS closed,
          COUNT(p.student_id) AS total_count,
          COALESCE(SUM(CASE WHEN p.submitted_count=2 THEN 1 ELSE 0 END),0) AS completed_count,
          COALESCE(SUM(CASE WHEN p.submitted_count=1 THEN 1 ELSE 0 END),0) AS in_progress_count,
          COALESCE(SUM(CASE WHEN p.submitted_count=0 THEN 1 ELSE 0 END),0) AS not_started_count
        FROM screening_task t JOIN school_class c ON c.id=t.class_id
        LEFT JOIN (
          SELECT ts.task_id,ts.student_id,COUNT(DISTINCT r.scale_type) AS submitted_count
          FROM screening_task_student ts LEFT JOIN scale_record r
            ON r.user_id=ts.student_id AND r.batch_id=ts.batch_id AND r.scale_type IN ('PHQ9','GAD7')
          GROUP BY ts.task_id,ts.student_id
        ) p ON p.task_id=t.id
        WHERE c.teacher_id=#{teacherId}
        """;

    @Select("<script>" + TEACHER_QUERY + """
        <if test="classId != null">AND t.class_id=#{classId}</if>
        GROUP BY t.id,t.class_id,c.class_name,t.title,t.deadline,t.created_at ORDER BY t.id DESC
        </script>
        """)
    Page<ScreeningTaskVO> teacherPage(Page<ScreeningTaskVO> page, @Param("teacherId") Long teacherId,
                                    @Param("classId") Long classId);

    String STUDENT_QUERY = """
        SELECT t.id,t.title,c.class_name,ts.batch_id,t.deadline,
          (t.deadline &lt;= CURRENT_TIMESTAMP) AS closed,
          (SELECT COUNT(DISTINCT r.scale_type) FROM scale_record r
           WHERE r.user_id=ts.student_id AND r.batch_id=ts.batch_id
           AND r.scale_type IN ('PHQ9','GAD7')) AS submitted_count
        FROM screening_task_student ts JOIN screening_task t ON t.id=ts.task_id
        JOIN school_class c ON c.id=t.class_id WHERE ts.student_id=#{studentId}
        """;

    @Select("<script>" + STUDENT_QUERY + " ORDER BY t.id DESC</script>")
    Page<StudentTaskVO> studentPage(Page<StudentTaskVO> page, @Param("studentId") Long studentId);

    @Select("<script>" + STUDENT_QUERY + " AND t.id=#{taskId}</script>")
    StudentTaskVO studentTask(@Param("studentId") Long studentId, @Param("taskId") Long taskId);

    @Select("<script>" + STUDENT_QUERY + " AND ts.batch_id=#{batchId}</script>")
    StudentTaskVO assignedBatch(@Param("studentId") Long studentId, @Param("batchId") String batchId);

    // 在账号锁之后取数据库时间，等待锁的请求也必须重新遵守截止时间。
    @Select("SELECT CURRENT_TIMESTAMP")
    java.time.LocalDateTime databaseNow();
}
