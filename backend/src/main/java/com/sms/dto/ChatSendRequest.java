package com.sms.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class ChatSendRequest {

    @NotBlank(message = "内容不能为空")
    @Size(max = 2000, message = "内容长度不能超过2000字")
    private String content;
}
