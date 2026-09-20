package com.sms.common.enums;

/**
 * 量表类型
 */
public enum ScaleType {
    PHQ9("PHQ-9", "抑郁筛查量表", 9),
    GAD7("GAD-7", "焦虑筛查量表", 7);

    private final String name;
    private final String desc;
    private final int questionCount;

    ScaleType(String name, String desc, int questionCount) {
        this.name = name;
        this.desc = desc;
        this.questionCount = questionCount;
    }

    public String getName() {
        return name;
    }

    public String getDesc() {
        return desc;
    }

    public int getQuestionCount() {
        return questionCount;
    }
}
