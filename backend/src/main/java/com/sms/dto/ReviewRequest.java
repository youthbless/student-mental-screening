package com.sms.dto;

import lombok.Data;

@Data
public class ReviewRequest {

    /** 审核备注（可选） */
    private String reviewRemark;
}
