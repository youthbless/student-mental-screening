package com.sms.common.enums;

/**
 * 用户角色（简单 RBAC）
 */
public enum Role {
    STUDENT("学生"),
    COUNSELOR("心理咨询师"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
