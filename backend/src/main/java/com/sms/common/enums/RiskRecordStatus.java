package com.sms.common.enums;

/** 预警记录的处理状态。数据库与接口按枚举名称存储和传输字符串。 */
public enum RiskRecordStatus {
    PENDING,
    REVIEWED;

    /** 与字符串字面量 equals 的行为一致：区分大小写；null 或未知值返回 null。 */
    public static RiskRecordStatus parse(String value) {
        for (RiskRecordStatus status : values()) {
            if (status.name().equals(value)) return status;
        }
        return null;
    }
}
