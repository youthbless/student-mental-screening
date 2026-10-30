package com.sms.vo;

import lombok.Data;

import java.util.List;

@Data
public class KnowledgeAnswerVO {
    private String answer;
    private List<KnowledgeEntryVO> sources;
    private boolean crisis;
    private boolean insufficient;
    private boolean degraded;
}
