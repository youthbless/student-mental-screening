package com.sms.common.enums;

/**
 * 风险等级（红黄绿三级）
 */
public enum RiskLevel {
    GREEN("绿", "低风险"),
    YELLOW("黄", "中风险"),
    RED("红", "高风险");

    private final String label;
    private final String desc;

    RiskLevel(String label, String desc) {
        this.label = label;
        this.desc = desc;
    }

    public String getLabel() {
        return label;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 取两个等级中的较高者
     */
    public static RiskLevel max(RiskLevel a, RiskLevel b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.ordinal() >= b.ordinal() ? a : b;
    }
}
