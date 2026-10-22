package com.sms.service;

import cn.hutool.json.JSONUtil;
import com.sms.common.enums.ScaleType;
import com.sms.entity.ScaleRecord;
import com.sms.entity.ScreeningIntake;
import com.sms.vo.ScreeningDecision;
import org.springframework.stereotype.Component;
import java.util.*;

/** 固定版本的成人演示规则。数据库旧颜色阈值及模型输出不能覆盖此版本。 */
@Component
public class RiskEngine {
    public static final String VERSION="screening-demo-20261016-v1";
    public static final int REVIEW_CUTOFF=10;

    public ScreeningDecision evaluate(List<ScaleRecord> records,ScreeningIntake intake) {
        var types=new HashSet<String>(); var reasons=new ArrayList<String>(); var explanations=new ArrayList<String>();
        boolean depression=false,anxiety=false,safety=false;
        for (var record:records) {
            String type=record.getScaleType(); types.add(type);
            int score=record.getTotalScore();
            if ("PHQ9".equals(type)) {
                depression=score>=REVIEW_CUTOFF;
                var answers=JSONUtil.toList(record.getAnswers(),Integer.class);
                safety=answers.size()==9 && answers.get(8)!=null && answers.get(8)>=1;
            } else if ("GAD7".equals(type)) anxiety=score>=REVIEW_CUTOFF;
            explanations.add(("PHQ9".equals(type)?"PHQ-9":"GAD-7")+" 总分 "+score+
                    (score>=REVIEW_CUTOFF?"，达到本版提示界值 10":"，未达到本版提示界值 10"));
        }
        if (depression) reasons.add("DEPRESSION_CUTOFF");
        if (anxiety) reasons.add("ANXIETY_CUTOFF");
        if (safety) reasons.add("SAFETY_ITEM");
        if ("MODERATE".equals(intake.getImpact()) || "SEVERE".equals(intake.getImpact())) reasons.add("FUNCTIONAL_IMPACT");
        if ("YES".equals(intake.getHelpSeeking())) reasons.add("HELP_REQUESTED");
        boolean complete=types.containsAll(Set.of("PHQ9","GAD7"));
        String direction=!complete?"INCOMPLETE":depression?(anxiety?"BOTH":"DEPRESSION"):(anxiety?"ANXIETY":"BELOW_CUTOFFS");
        if (!complete) explanations.add("本轮未完成，不输出全轮关注方向，不用历史或缺失数据补齐");
        if (safety) explanations.add("PHQ-9 第 9 题非零，需及时进一步安全评估；不等同于当前即刻危险");
        if (reasons.contains("FUNCTIONAL_IMPACT")) explanations.add("自报明显学习生活影响，建议人工复核，不改变量表得分");
        if (reasons.contains("HELP_REQUESTED")) explanations.add("主动表达求助意愿，建议人工复核，不改变量表得分");
        explanations.add("未提供的信息保持未知；未达到界值或安全题为零均不能保证没有风险；本结果不构成诊断");
        return new ScreeningDecision(direction,safety,!reasons.isEmpty(),List.copyOf(reasons),String.join("；",explanations));
    }

    public String severity(ScaleType type,int score) {
        if (score>=20 && type==ScaleType.PHQ9) return "SEVERE";
        if (score>=15) return type==ScaleType.PHQ9?"MODERATELY_SEVERE":"SEVERE";
        if (score>=10) return "MODERATE";
        if (score>=5) return "MILD";
        return "NONE";
    }
}
