package com.sms.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    private String token;

    private UserVO user;

    /** 学生是否已签署知情同意书（仅学生角色时有意义） */
    private boolean consentAgreed;
}
