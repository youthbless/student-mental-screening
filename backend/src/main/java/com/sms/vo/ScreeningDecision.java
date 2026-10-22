package com.sms.vo;

import java.util.List;

public record ScreeningDecision(String focusDirection,boolean safetyConcern,boolean reviewRequired,
                                List<String> reviewReasons,String explanation) {}
