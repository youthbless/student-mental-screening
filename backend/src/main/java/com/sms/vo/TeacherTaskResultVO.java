package com.sms.vo;

import lombok.Data;
import java.time.LocalDateTime;

/** 教师本轮最小投影，禁止复用包含自述、答案或 AI 内容的实体。 */
@Data
public class TeacherTaskResultVO {
    private Long studentId;
    private String realName;
    private String studentNo;
    private Boolean enabled;
    private Long classId;
    private String className;
    private String completionStatus;
    private Integer phq9Score;
    private String phq9Severity;
    private LocalDateTime phq9SubmittedAt;
    private Integer gad7Score;
    private String gad7Severity;
    private LocalDateTime gad7SubmittedAt;
    private LocalDateTime completedAt;
    private String focusDirection;
    private Boolean safetyConcern;
    private Boolean reviewRequired;
    private String ruleVersion;
    private Boolean summaryShared;
    private String duration;
    private String impact;
}
