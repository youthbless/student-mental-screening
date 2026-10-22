package com.sms.vo;

import lombok.Data;

@Data
public class TeacherStudentVO {
    private Long id;
    private String realName;
    private String studentNo;
    private Boolean enabled;
    private Long classId;
    private String className;
}
