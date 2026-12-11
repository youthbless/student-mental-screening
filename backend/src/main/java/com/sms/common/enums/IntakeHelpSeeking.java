package com.sms.common.enums;

/** 初筛补充信息中“是否希望得到人工帮助”的选项码。数据库与接口按枚举名称存取字符串。 */
public enum IntakeHelpSeeking {
    NOT_PROVIDED,
    DECLINED,
    UNSURE,
    YES,
    NO;

    /** 与字符串字面量 equals 的行为一致：区分大小写，null 安全。 */
    public boolean matches(String value) {
        return name().equals(value);
    }
}
