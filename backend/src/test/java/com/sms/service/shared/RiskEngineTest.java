package com.sms.service.shared;

import cn.hutool.json.JSONUtil;
import com.sms.common.enums.ScaleType;
import com.sms.entity.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RiskEngineTest {
    private final RiskEngine engine=new RiskEngine();
    private ScreeningIntake intake(String impact,String help) {
        var i=new ScreeningIntake();i.setImpact(impact);i.setHelpSeeking(help);return i;
    }
    private ScaleRecord record(String type,int score,int q9) {
        var r=new ScaleRecord();r.setScaleType(type);r.setTotalScore(score);
        var answers=new ArrayList<>(Collections.nCopies(type.equals("PHQ9")?9:7,0));
        if (type.equals("PHQ9")) answers.set(8,q9);
        r.setAnswers(JSONUtil.toJsonStr(answers));return r;
    }
    @ParameterizedTest
    @CsvSource({"PHQ9,4,NONE","PHQ9,5,MILD","PHQ9,9,MILD","PHQ9,10,MODERATE","PHQ9,14,MODERATE",
      "PHQ9,15,MODERATELY_SEVERE","PHQ9,19,MODERATELY_SEVERE","PHQ9,20,SEVERE","PHQ9,27,SEVERE",
      "GAD7,4,NONE","GAD7,5,MILD","GAD7,9,MILD","GAD7,10,MODERATE","GAD7,14,MODERATE","GAD7,15,SEVERE","GAD7,21,SEVERE"})
    void severityBoundariesRemainIndependent(String type,int score,String severity) {
        assertEquals(severity,engine.severity(ScaleType.valueOf(type),score));
    }
    @ParameterizedTest
    @CsvSource({"9,9,BELOW_CUTOFFS,false","10,9,DEPRESSION,true","9,10,ANXIETY,true","10,10,BOTH,true","20,21,BOTH,true"})
    void focusUsesBothScoresWithoutSummingOrInferringDisease(int phq,int gad,String focus,boolean review) {
        var d=engine.evaluate(List.of(record("PHQ9",phq,0),record("GAD7",gad,0)),intake("NOT_PROVIDED","NOT_PROVIDED"));
        assertEquals(focus,d.focusDirection());assertEquals(review,d.reviewRequired());assertFalse(d.safetyConcern());
    }
    @Test void nonzeroSafetyItemIsIndependentAndDoesNotWaitForCompanion() {
        for(int q=1;q<=3;q++) {
            var d=engine.evaluate(List.of(record("PHQ9",q,q)),intake("NONE","NO"));
            assertEquals("INCOMPLETE",d.focusDirection());assertTrue(d.safetyConcern());assertTrue(d.reviewRequired());
            assertTrue(d.explanation().contains("不等同于当前即刻危险"));
        }
    }
    @Test void highTotalDoesNotBecomeASafetyConcern() {
        var d=engine.evaluate(List.of(record("PHQ9",24,0),record("GAD7",21,0)),intake("NONE","NO"));
        assertTrue(d.reviewRequired());assertFalse(d.safetyConcern());
    }
    @Test void lowScoresWithMarkedImpactOrHelpRequestStillNeedReview() {
        for(var i:List.of(intake("MODERATE","NO"),intake("SEVERE","NO"),intake("NONE","YES"))) {
            var d=engine.evaluate(List.of(record("PHQ9",0,0),record("GAD7",0,0)),i);
            assertEquals("BELOW_CUTOFFS",d.focusDirection());assertTrue(d.reviewRequired());assertFalse(d.safetyConcern());
        }
    }
    @Test void declinedOrMissingContextIsNotInventedAsImpactOrNeed() {
        var d=engine.evaluate(List.of(record("GAD7",0,0)),intake("DECLINED","NOT_PROVIDED"));
        assertFalse(d.reviewRequired());assertEquals("INCOMPLETE",d.focusDirection());
        assertTrue(d.explanation().contains("保持未知"));assertTrue(d.explanation().contains("不能保证没有风险"));
    }
}
