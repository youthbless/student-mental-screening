package com.sms.common.enums;

/** 初筛补充信息中“困扰持续时间”的选项码。数据库与接口按枚举名称存取字符串。 */
public enum IntakeDuration {
    NOT_PROVIDED,
    DECLINED,
    UNSURE,
    NO_DISTRESS,
    UNDER_TWO_WEEKS,
    TWO_WEEKS_TO_MONTH,
    ONE_TO_THREE_MONTHS,
    OVER_THREE_MONTHS;

    /** 与字符串字面量 equals 的行为一致：区分大小写，null 安全。 */
    public boolean matches(String value) {
        return name().equals(value);
    }
}
