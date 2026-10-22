package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.entity.SchoolClass;
import com.sms.mapper.ClassStudentMapper;
import com.sms.mapper.SchoolClassMapper;
import com.sms.vo.TeacherClassVO;
import com.sms.vo.TeacherStudentVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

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
        validatePage(page, size);
        return classes.selectTeacherPage(new Page<>(page, size), teacherId, searchTerm(keyword));
    }

    public Page<TeacherStudentVO> members(Long classId, int page, int size, String keyword) {
        Long teacherId = scope.teacherId();
        validatePage(page, size);
        if (classId == null || classId < 1) throw new BizException(400, "班级 ID 不正确");
        String term = searchTerm(keyword);
        if (classes.selectOne(new LambdaQueryWrapper<SchoolClass>().eq(SchoolClass::getId, classId)
                .eq(SchoolClass::getTeacherId, teacherId)) == null) throw new BizException(ResultCode.NOT_FOUND);
        // 查询再次包含负责教师条件，检查后发生改派也不会读到别班学生。
        return students.selectTeacherStudents(new Page<>(page, size), classId, teacherId, term);
    }

    private void validatePage(int page, int size) {
        if (page < 1 || size < 1 || size > 50) throw new BizException(400, "页码须大于 0，每页 1–50 条");
    }

    private String searchTerm(String keyword) {
        if (keyword != null && keyword.length() > 80) throw new BizException(400, "搜索词最多 80 个字符");
        return StringUtils.hasText(keyword) ? "%" + keyword.trim().replace("\\", "\\\\")
                .replace("%", "\\%").replace("_", "\\_") + "%" : null;
    }
}
