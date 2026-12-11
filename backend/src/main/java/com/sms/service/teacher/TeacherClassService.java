package com.sms.service.teacher;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.utils.PageParams;
import com.sms.common.ResultCode;
import com.sms.utils.SqlLike;
import com.sms.entity.SchoolClass;
import com.sms.mapper.ClassStudentMapper;
import com.sms.mapper.SchoolClassMapper;
import com.sms.vo.TeacherClassVO;
import com.sms.vo.TeacherStudentVO;
import org.springframework.stereotype.Service;

@Service
public class TeacherClassService {
    private final SchoolClassMapper classes;
    private final ClassStudentMapper students;
    private final TeacherDataScope scope;

    public TeacherClassService(SchoolClassMapper classes, ClassStudentMapper students, TeacherDataScope scope) {
        this.classes = classes; this.students = students; this.scope = scope;
    }

    public Page<TeacherClassVO> list(int page, int size, String keyword) {
        Long teacherId = scope.teacherId();
        PageParams.validate(page, size);
        return classes.selectTeacherPage(new Page<>(page, size), teacherId, searchTerm(keyword));
    }

    public Page<TeacherStudentVO> members(Long classId, int page, int size, String keyword) {
        Long teacherId = scope.teacherId();
        PageParams.validate(page, size);
        if (classId == null || classId < 1) throw new BizException(400, "班级 ID 不正确");
        String term = searchTerm(keyword);
        if (classes.selectOne(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getId, classId)
                .eq(SchoolClass::getTeacherId, teacherId)) == null) throw new BizException(ResultCode.NOT_FOUND);
        // 查询再次包含负责教师条件，检查后发生改派也不会读到别班学生。
        return students.selectTeacherStudents(new Page<>(page, size), classId, teacherId, term);
    }

    private String searchTerm(String keyword) {
        if (keyword != null && keyword.length() > 80) throw new BizException(400, "搜索词最多 80 个字符");
        return SqlLike.contains(keyword);
    }
}
