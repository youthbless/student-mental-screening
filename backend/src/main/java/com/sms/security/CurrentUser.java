package com.sms.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户信息（从 JWT 解析）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CurrentUser {

    private Long userId;

    private String username;

    private String role;

    private String realName;

    private Long tokenVersion;

    public CurrentUser(Long userId, String username, String role, String realName) {
        this(userId, username, role, realName, null);
    }
}
