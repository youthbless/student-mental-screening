package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class SchoolClassVO {
    private Long id;
    private String className;
    private Long teacherId;
    private String teacherName;
    private String teacherUsername;
    private Boolean teacherEnabled;
    private Long studentCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
