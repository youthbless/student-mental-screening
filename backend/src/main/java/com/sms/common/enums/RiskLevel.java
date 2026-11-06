package com.sms.common.enums;

/**
 * 仅供历史看板饼图使用的绿/黄/红标签。
 * 饼图计数来自已有旧报告的 risk_level，不是新的测量，也不是现行预警（SAFETY / REVIEW）。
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
