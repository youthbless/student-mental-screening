package com.sms.vo;

import lombok.Data;

@Data
public class ScreeningIntakeVO {
    private String narrative;
    private String duration;
    private String impact;
    private String helpSeeking;
    private Boolean adultConfirmed;
    private Boolean shareSummary;
    private boolean saved;
    private boolean locked;
    private String ruleVersion;
}
