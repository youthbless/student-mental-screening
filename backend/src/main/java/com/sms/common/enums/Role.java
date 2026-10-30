package com.sms.common.enums;

/**
 * 用户角色（简单 RBAC）
 */
public enum Role {
    STUDENT("学生"),
    COUNSELOR("教师"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 判断角色字符串是否等于本枚举名；null 安全（与字符串字面量 equals 的行为一致）。
     * 数据库与 JSON 中角色以字符串存储，比较统一走此方法，避免字面量散落。
     */
    public boolean matches(String value) {
        return name().equals(value);
    }
}
