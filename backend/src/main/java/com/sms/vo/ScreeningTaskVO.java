package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDateTime;

/** 教师仅查看任务组织和完成数量，不返回学生答案、分数或报告。 */
@Data
public class ScreeningTaskVO {
    private Long id;
    private Long classId;
    private String className;
    private String title;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deadline;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    private boolean closed;
    private long totalCount;
    private long completedCount;
    private long inProgressCount;
    private long notStartedCount;
}
