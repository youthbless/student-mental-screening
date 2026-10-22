package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.entity.SchoolClass;
import com.sms.vo.SchoolClassVO;
import com.sms.vo.TeacherClassVO;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SchoolClassMapper extends BaseMapper<SchoolClass> {
    @Select("""
        <script>
        SELECT c.id, c.class_name,
          (SELECT COUNT(*) FROM class_student cs JOIN sys_user s ON s.id=cs.student_id
           WHERE cs.class_id=c.id AND s.role='STUDENT') AS student_count
        FROM school_class c WHERE c.teacher_id=#{teacherId}
        <if test="keyword != null">AND c.class_name LIKE #{keyword}</if>
        ORDER BY c.id DESC
        </script>
        """)
    Page<TeacherClassVO> selectTeacherPage(Page<TeacherClassVO> page, @Param("teacherId") Long teacherId,
                                         @Param("keyword") String keyword);

    @Select("""
        <script>
        SELECT c.id, c.class_name, c.teacher_id, t.real_name AS teacher_name,
               t.username AS teacher_username, t.enabled AS teacher_enabled,
               (SELECT COUNT(*) FROM class_student cs WHERE cs.class_id=c.id) AS student_count,
               c.created_at, c.updated_at
        FROM school_class c JOIN sys_user t ON t.id=c.teacher_id
        <if test="keyword != null">
          WHERE c.class_name LIKE #{keyword} OR t.real_name LIKE #{keyword} OR t.username LIKE #{keyword}
        </if>
        ORDER BY c.id DESC
        </script>
        """)
    Page<SchoolClassVO> selectClassPage(Page<SchoolClassVO> page, @Param("keyword") String keyword);

    @Select("SELECT * FROM school_class WHERE id=#{id} FOR UPDATE")
    SchoolClass selectForUpdate(@Param("id") Long id);
}
