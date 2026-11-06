package com.sms.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.Map;

/** 任务元数据，以及按已有作答、报告和预警行汇总的人数／条数。不是新的测量，也不含个人身份、分数明细或共享摘要。 */
@Data
public class TeacherTaskStatisticsVO {
    private Long taskId;
    private String taskTitle;
    private String className;
    private LocalDateTime deadline;
    private Boolean closed;
    private Long publishedCount;
    private long visibleCount;
    private long notStartedCount;
    private long inProgressCount;
    private long completedCount;
    private long classifiableCount;
    private long unknownCompletedCount;
    private Map<String,Long> focusCounts;
    private Map<String,Long> phq9SeverityCounts;
    private Map<String,Long> gad7SeverityCounts;
    private Map<String,Long> unclassifiedCounts;
    private Map<String,Long> safetyCounts;
    private long pendingRecordCount;
    private long pendingStudentCount;
    private String ruleVersion;
    private LocalDateTime generatedAt;
}
