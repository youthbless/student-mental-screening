package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    /** 只在服务端写入 Cookie 时使用，不进入 JSON。 */
    @JsonIgnore
    private String token;

    private UserVO user;

    /** 学生是否已签署知情同意书（仅学生角色时有意义） */
    private boolean consentAgreed;
}
