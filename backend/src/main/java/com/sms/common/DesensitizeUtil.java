package com.sms.common;

import org.springframework.util.StringUtils;

/**
 * 脱敏工具（管理端展示学生信息时使用）
 */
public final class DesensitizeUtil {

    private DesensitizeUtil() {
    }

    /** 姓名脱敏：保留首字符，其余用 * */
    public static String maskName(String name) {
        if (!StringUtils.hasText(name)) {
            return "";
        }
        if (name.length() <= 1) {
            return name.charAt(0) + "*";
        }
        StringBuilder sb = new StringBuilder().append(name.charAt(0));
        for (int i = 1; i < name.length(); i++) {
            sb.append('*');
        }
        return sb.toString();
    }

    /** 手机号脱敏：保留前3后4，中间用 **** */
    public static String maskPhone(String phone) {
        if (!StringUtils.hasText(phone) || phone.length() < 7) {
            return phone == null ? "" : phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
