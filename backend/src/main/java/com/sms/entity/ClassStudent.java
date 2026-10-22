package com.sms.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("class_student")
public class ClassStudent {
    @TableId(value = "student_id", type = IdType.INPUT)
    private Long studentId;
    private Long classId;
    private LocalDateTime assignedAt;
}
