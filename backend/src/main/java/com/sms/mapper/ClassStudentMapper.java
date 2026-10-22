package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.entity.ClassStudent;
import com.sms.vo.ClassStudentVO;
import com.sms.vo.TeacherStudentVO;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ClassStudentMapper extends BaseMapper<ClassStudent> {
    @Select("SELECT * FROM class_student WHERE student_id=#{studentId} FOR UPDATE")
    ClassStudent selectForUpdate(@Param("studentId") Long studentId);

    @Select("""
        <script>
        SELECT s.id, s.real_name, s.student_no, s.enabled, c.id AS class_id, c.class_name
        FROM class_student cs JOIN sys_user s ON s.id=cs.student_id
        JOIN school_class c ON c.id=cs.class_id
        WHERE c.id=#{classId} AND c.teacher_id=#{teacherId} AND s.role='STUDENT'
        <if test="keyword != null">
          AND (s.real_name LIKE #{keyword} OR s.student_no LIKE #{keyword})
        </if>
        ORDER BY s.id DESC
        </script>
        """)
    Page<TeacherStudentVO> selectTeacherStudents(Page<TeacherStudentVO> page, @Param("classId") Long classId,
            @Param("teacherId") Long teacherId, @Param("keyword") String keyword);

    @Select("""
        <script>
        SELECT u.id, u.username, u.real_name, u.student_no, u.enabled,
               cs.class_id, c.class_name
        FROM sys_user u
        LEFT JOIN class_student cs ON cs.student_id=u.id
        LEFT JOIN school_class c ON c.id=cs.class_id
        WHERE u.role='STUDENT'
        <if test="candidates">AND u.enabled=1</if>
        <if test="classId != null">AND cs.class_id=#{classId}</if>
        <if test="keyword != null">
          AND (u.username LIKE #{keyword} OR u.real_name LIKE #{keyword} OR u.student_no LIKE #{keyword})
        </if>
        ORDER BY u.id DESC
        </script>
        """)
    Page<ClassStudentVO> selectStudentPage(Page<ClassStudentVO> page, @Param("classId") Long classId,
                                          @Param("keyword") String keyword, @Param("candidates") boolean candidates);
}
