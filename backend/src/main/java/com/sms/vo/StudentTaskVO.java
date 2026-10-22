package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class StudentTaskVO {
    private Long id;
    private String title;
    private String className;
    private String batchId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deadline;
    private boolean closed;
    private int submittedCount;
}
