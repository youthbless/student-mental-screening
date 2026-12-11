package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.sms.service.shared.ScreeningTaskService;
import com.sms.common.BizException;
import com.sms.dto.ScreeningIntakeRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.vo.StudentTaskVO;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ScreeningIntakeServiceTest {
    private ScreeningIntakeMapper rows;
    private ScreeningTaskService tasks;
    private ConsentService consent;
    private ScreeningIntakeService service;
    private StudentTaskVO task;
    @BeforeEach void setup() {
        rows=mock(ScreeningIntakeMapper.class);tasks=mock(ScreeningTaskService.class);consent=mock(ConsentService.class);
        var users=mock(UserMapper.class);var u=new User();u.setRole("STUDENT");when(users.selectForUpdate(7L)).thenReturn(u);
        task=new StudentTaskVO();task.setId(42L);task.setBatchId("fixed");
        when(tasks.studentTask(7L,42L)).thenReturn(task);
        service=new ScreeningIntakeService(rows,tasks,new StudentDataScope(users),consent,EncryptionKeys.forTests("intake-unit-test-key"));
    }
    private ScreeningIntakeRequest req() {
        var r=new ScreeningIntakeRequest();r.setAdultConfirmed(true);r.setShareSummary(false);return r;
    }
    @Test void optionalChoicesStayUnknownAndDoNotBecomeNoImpact() {
        var r=req();r.setImpact("DECLINED");r.setHelpSeeking("DECLINED");
        var v=service.save(7L,42L,r);
        assertEquals("NOT_PROVIDED",v.getDuration());assertEquals("DECLINED",v.getImpact());assertEquals("DECLINED",v.getHelpSeeking());
        assertFalse(v.getShareSummary());assertEquals("",v.getNarrative());
    }
    @Test void narrativeIsEncryptedAtRestAndDecryptedOnlyInOwnView() {
        var r=req();r.setNarrative("虚构困扰内容");
        var v=service.save(7L,42L,r);
        var saved=ArgumentCaptor.forClass(ScreeningIntake.class);verify(rows).insert(saved.capture());
        assertTrue(saved.getValue().getNarrative().startsWith("v1:"));assertFalse(saved.getValue().getNarrative().contains(r.getNarrative()));
        assertEquals(r.getNarrative(),v.getNarrative());assertEquals(7L,saved.getValue().getUserId());assertEquals(42L,saved.getValue().getTaskId());
        assertThrows(EncryptionUtil.DecryptionException.class,
                () -> EncryptionKeys.forTests("intake-unit-test-key").decryptForUser(saved.getValue().getNarrative(), 8L));
    }
    @Test void legacyPlaintextAndUnboundCiphertextStillRead() {
        var plain=new ScreeningIntake(); plain.setUserId(7L); plain.setNarrative("旧的明文自述");
        when(rows.selectById("fixed")).thenReturn(plain);
        assertEquals("旧的明文自述", service.get(7L,42L).getNarrative());
        var legacy=new ScreeningIntake(); legacy.setUserId(7L);
        legacy.setNarrative(EncryptionUtil.encrypt("旧密文自述", EncryptionUtil.deriveKey("intake-unit-test-key")));
        when(rows.selectById("fixed")).thenReturn(legacy);
        assertEquals("旧密文自述", service.get(7L,42L).getNarrative());
    }
    @Test void adultDeclarationIsRequiredWithoutCollectingBirthDate() {
        var r=req();r.setAdultConfirmed(false);
        assertEquals(400,assertThrows(BizException.class,()->service.save(7L,42L,r)).getCode());
        verify(rows,never()).insert(any(ScreeningIntake.class));
    }
    @Test void unsupportedChoiceIsRejectedRatherThanStored() {
        var r=req();r.setImpact("EVERYTHING_IS_FINE");assertThrows(BizException.class,()->service.save(7L,42L,r));
        verify(rows,never()).insert(any(ScreeningIntake.class));
    }
    @Test void contextCannotBeRewrittenAfterFirstScale() {
        task.setSubmittedCount(1);var existing=new ScreeningIntake();existing.setUserId(7L);when(rows.selectById("fixed")).thenReturn(existing);
        assertEquals(409,assertThrows(BizException.class,()->service.save(7L,42L,req())).getCode());
        verify(rows,never()).updateById(any(ScreeningIntake.class));
    }
    @Test void partiallyCompleteLegacyRoundMayAddContextOnce() {
        task.setSubmittedCount(1);assertTrue(service.save(7L,42L,req()).isLocked());verify(rows).insert(any(ScreeningIntake.class));
    }
    @Test void sharingCanBeRevokedAfterDeadlineAndWithoutRenewedGeneralConsent() {
        var row=new ScreeningIntake();row.setUserId(7L);row.setShareSummary(true);when(rows.selectById("fixed")).thenReturn(row);
        service.sharing(7L,42L,false);assertFalse(row.getShareSummary());verifyNoInteractions(consent);
    }
    @Test void grantingSharingRequiresGeneralConsentAndExistingOwnAssignment() {
        var existing=new ScreeningIntake();existing.setUserId(7L);when(rows.selectById("fixed")).thenReturn(existing);service.sharing(7L,42L,true);
        verify(consent).requireAgreed(7L);verify(tasks).studentTask(7L,42L);
    }
}
