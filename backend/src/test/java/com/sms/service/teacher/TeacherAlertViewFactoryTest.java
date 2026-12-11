package com.sms.service.teacher;

import com.sms.service.shared.RiskEngine;
import com.sms.mapper.projection.RiskEvidenceRow;
import com.sms.vo.RiskRecordVO;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class TeacherAlertViewFactoryTest {
    RiskEvidenceRow valid() {
        var row=new RiskEvidenceRow(); row.setId(8L); row.setUserId(10L); row.setRealName("学生甲");
        row.setSourceValid(true); row.setRuleVersion(RiskEngine.VERSION); row.setAssessmentRuleVersion(RiskEngine.VERSION);
        row.setLevel("REVIEW"); row.setReviewRequired(true); row.setSafetyConcern(false);
        row.setPhq9Score(12); row.setPhq9Severity("MODERATE"); row.setEvidenceCreatedAt(LocalDateTime.of(2026,10,18,10,0));
        row.setReason("PRIVATE-HELP-IMPACT");return row;
    }
    @Test void exposesOnlyVersionMatchedPublicScaleInterpretation() {
        var row=valid();var vo=TeacherAlertViewFactory.create(row);
        assertEquals("AVAILABLE",vo.getEvidenceStatus()); assertEquals(10,vo.getReviewCutoff());
        assertEquals(true,vo.getPhq9CutoffHit()); assertNull(vo.getGad7CutoffHit());
        assertNotEquals("学生甲",vo.getRealName()); assertFalse(vo.getReason().contains("PRIVATE"));
        assertEquals(RiskRecordVO.class,vo.getClass());
    }
    @Test void lowScoreSafetyRemainsIndependentFromCutoff() {
        var row=valid();row.setPhq9Score(1);row.setLevel("SAFETY");row.setSafetyConcern(true);
        var vo=TeacherAlertViewFactory.create(row);
        assertFalse(vo.getPhq9CutoffHit()); assertTrue(vo.getSafetyConcern());assertTrue(vo.getReason().contains("非零"));
    }
    @Test void gadOnlyNeverMeansPhqSafetyWasAnsweredNegative() {
        var row=valid();row.setPhq9Score(null);row.setGad7Score(10);row.setGad7Severity("MODERATE");
        var vo=TeacherAlertViewFactory.create(row);
        assertEquals("AVAILABLE",vo.getEvidenceStatus());assertNull(vo.getSafetyConcern());assertTrue(vo.getGad7CutoffHit());
    }
    @Test void lowScorePrivateTriggerHasOnlyGenericReviewPrompt() {
        var row=valid();row.setPhq9Score(0);row.setGad7Score(0);
        var vo=TeacherAlertViewFactory.create(row);
        assertTrue(vo.getReviewRequired());assertFalse(vo.getPhq9CutoffHit());assertFalse(vo.getGad7CutoffHit());
        assertFalse(vo.getReason().contains("求助"));assertFalse(vo.getReason().contains("影响"));
    }
    @Test void legacyNeverReceivesCurrentThresholdOrPrivateOriginalReason() {
        var row=valid();row.setRuleVersion(null);row.setLevel("RED");
        var vo=TeacherAlertViewFactory.create(row);
        assertEquals("LEGACY",vo.getEvidenceStatus());assertNull(vo.getReviewCutoff());assertNull(vo.getPhq9Score());
        assertEquals("RED",vo.getLevel());assertFalse(vo.getReason().contains("PRIVATE"));
    }
    @Test void unknownVersionCannotBorrowPresentRules() {
        var row=valid();row.setRuleVersion("future-v2");row.setAssessmentRuleVersion("future-v2");
        var vo=TeacherAlertViewFactory.create(row);
        assertEquals("UNSUPPORTED_VERSION",vo.getEvidenceStatus());assertNull(vo.getPhq9CutoffHit());assertNull(vo.getReviewCutoff());
    }
    @Test void invalidSourcesAndVersionMismatchDiscardAllDetailedEvidence() {
        for (int mode=0;mode<2;mode++) {
            var row=valid();if(mode==0)row.setSourceValid(false);else row.setAssessmentRuleVersion("other");
            var vo=TeacherAlertViewFactory.create(row);
            assertEquals("UNAVAILABLE",vo.getEvidenceStatus());assertNull(vo.getPhq9Score());assertNull(vo.getPhq9Severity());
            assertNull(vo.getEvidenceCreatedAt());assertNull(vo.getSafetyConcern());
        }
    }
    @Test void contradictorySafetyAndReviewMetadataCannotPretendToBeComplete() {
        for (int mode=0;mode<4;mode++) {
            var row=valid();
            if(mode==0)row.setLevel("SAFETY");if(mode==1)row.setSafetyConcern(null);
            if(mode==2)row.setReviewRequired(false);if(mode==3){row.setPhq9Score(null);row.setSafetyConcern(true);}
            assertEquals("UNAVAILABLE",TeacherAlertViewFactory.create(row).getEvidenceStatus());
        }
    }
}
