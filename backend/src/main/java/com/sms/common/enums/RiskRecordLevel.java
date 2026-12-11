package com.sms.common.enums;

/** 预警记录的现行级别。历史数据中的 RED / YELLOW 不属于现行级别，解析后按未知处理。 */
public enum RiskRecordLevel {
    SAFETY,
    REVIEW;

    /** 与字符串字面量 equals 的行为一致：区分大小写；null 或未知值返回 null。 */
    public static RiskRecordLevel parse(String value) {
        for (RiskRecordLevel level : values()) {
            if (level.name().equals(value)) return level;
        }
        return null;
    }
}
