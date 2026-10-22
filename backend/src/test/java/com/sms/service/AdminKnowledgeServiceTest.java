package com.sms.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sms.common.BizException;
import com.sms.dto.*;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.*;
import com.sms.vo.KnowledgeArticleVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminKnowledgeServiceTest {
    KnowledgeArticleMapper articles;
    KnowledgeVersionMapper versions;
    UserMapper users;
    AuditLogMapper logs;
    AdminKnowledgeService service;
    KnowledgeArticle article;
    KnowledgeVersion version;
    @BeforeAll static void metadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),""),KnowledgeVersion.class);
    }
    @BeforeEach void setup() {
        articles=mock(KnowledgeArticleMapper.class);versions=mock(KnowledgeVersionMapper.class);
        users=mock(UserMapper.class);logs=mock(AuditLogMapper.class);
        service=new AdminKnowledgeService(articles,versions,users,logs);
        UserContext.set(new CurrentUser(1L,"admin","ADMIN","管理员",0L));
        when(users.lockEnabledAdminIds()).thenReturn(List.of(1L));
        article=new KnowledgeArticle();article.setId(10L);article.setCurrentVersion(2);article.setRevision(5L);article.setEnabled(false);
        version=new KnowledgeVersion();version.setId(20L);
        when(articles.selectForUpdate(10L)).thenReturn(article);
        when(versions.selectVersion(10L,2)).thenReturn(version);
        when(articles.change(any())).thenReturn(1);when(versions.recordReview(any())).thenReturn(1);
        when(articles.selectCurrent(anyLong())).thenReturn(new KnowledgeArticleVO());
    }
    @AfterEach void cleanup(){UserContext.clear();}

    @Test void newContentIsDisabledWithAnUnreviewedIndependentVersion() {
        doAnswer(call->{call.<KnowledgeArticle>getArgument(0).setId(10L);return 1;}).when(articles).insert(any(KnowledgeArticle.class));
        service.save(null,content());
        verify(articles).insert(argThat((KnowledgeArticle row)->!row.getEnabled()&&row.getCurrentVersion()==1&&row.getRevision()==0));
        verify(versions).insert(argThat((KnowledgeVersion row)->row.getArticleId()==10&&row.getVersion()==1
                &&row.getReviewerName()==null&&row.getCreatedBy()==1&&row.getSourceUrl().equals("https://example.org/source")));
    }
    @Test void contentRevisionDisablesAndNeverCopiesOldApproval() {
        article.setEnabled(true);service.save(10L,content());
        assertFalse(article.getEnabled());assertEquals(3,article.getCurrentVersion());
        verify(versions).insert(argThat((KnowledgeVersion row)->row.getVersion()==3&&row.getReviewerName()==null));
        verify(versions,never()).updateById(any(KnowledgeVersion.class));
    }
    @Test void unreviewedCurrentVersionCannotBeEnabled() {
        assertEquals(400,assertThrows(BizException.class,()->service.setStatus(10L,status(true))).getCode());
        verify(articles,never()).change(any());verifyNoInteractions(logs);
    }
    @Test void reviewRecordsExternalReviewerSeparatelyAndDoesNotEnable() {
        service.recordReview(10L,review());
        assertFalse(article.getEnabled());assertEquals("外部虚构审核人",version.getReviewerName());
        assertEquals(1L,version.getReviewRecordedBy());assertEquals(LocalDate.now(),version.getReviewedOn());
        verify(articles).change(article);verify(logs).insert(argThat((AuditLog log)->!log.getDetail().contains("测试依据")));
    }
    @Test void reviewRecordCannotBeOverwritten() {
        version.setReviewerName("原审核人");
        assertEquals(409,assertThrows(BizException.class,()->service.recordReview(10L,review())).getCode());
        verify(versions,never()).recordReview(any());
    }
    @Test void reviewedVersionCanBeEnabledOrDisabledWithoutNewContent() {
        approve();service.setStatus(10L,status(true));assertTrue(article.getEnabled());
        service.setStatus(10L,status(false));assertFalse(article.getEnabled());
        verify(logs,times(2)).insert(any(AuditLog.class));
    }
    @Test void staleEditReviewAndStatusAllRejectWithoutContentMutation() {
        article.setRevision(6L);
        assertEquals(409,assertThrows(BizException.class,()->service.save(10L,content())).getCode());
        assertEquals(409,assertThrows(BizException.class,()->service.recordReview(10L,review())).getCode());
        assertEquals(409,assertThrows(BizException.class,()->service.setStatus(10L,status(false))).getCode());
        verifyNoInteractions(versions,logs);
    }
    @Test void missingRevisionAndLostAdministratorPermissionAreRejected() {
        var request=content();request.setExpectedRevision(null);
        assertEquals(400,assertThrows(BizException.class,()->service.save(10L,request)).getCode());
        when(users.lockEnabledAdminIds()).thenReturn(List.of(9L));
        assertEquals(403,assertThrows(BizException.class,()->service.save(null,content())).getCode());
        verifyNoInteractions(versions,logs);
    }
    @Test void badLinksBlankAndOversizedContentAreRejected() {
        for(String url:List.of("javascript:alert(1)","file:///private","https://user:secret@example.org/","relative/path","https://example.org/a b")) {
            var request=content();request.setSourceUrl(url);assertThrows(BizException.class,()->service.save(null,request));
        }
        var blank=content();blank.setCategory(" ");assertThrows(BizException.class,()->service.save(null,blank));
        var large=content();large.setManifestations("字".repeat(5001));assertThrows(BizException.class,()->service.save(null,large));
        verifyNoInteractions(versions,logs);
    }
    @Test void futureOrMissingReviewEvidenceCannotBeRecorded() {
        var future=review();future.setReviewedOn(LocalDate.now().plusDays(1));
        assertThrows(BizException.class,()->service.recordReview(10L,future));
        var blank=review();blank.setReviewEvidence(" ");
        assertThrows(BizException.class,()->service.recordReview(10L,blank));
        verify(versions,never()).recordReview(any());
    }
    @Test void conditionalWriteOrAuditFailurePropagatesForTransactionalRollback() {
        when(articles.change(any())).thenReturn(0);
        assertEquals(409,assertThrows(BizException.class,()->service.save(10L,content())).getCode());
        verifyNoInteractions(logs);
        when(articles.change(any())).thenReturn(1);article.setCurrentVersion(2);approve();
        doThrow(new IllegalStateException("audit unavailable")).when(logs).insert(any(AuditLog.class));
        assertThrows(IllegalStateException.class,()->service.setStatus(10L,status(true)));
    }
    @Test void invalidPagesSearchAndMissingArticleAreExplicitErrors() {
        assertThrows(BizException.class,()->service.list(0,10,null,null));
        assertThrows(BizException.class,()->service.list(1,51,null,null));
        assertThrows(BizException.class,()->service.list(1,10,"字".repeat(81),null));
        when(articles.selectCurrent(999L)).thenReturn(null);
        assertEquals(404,assertThrows(BizException.class,()->service.detail(999L)).getCode());
        assertEquals(404,assertThrows(BizException.class,()->service.history(999L,1,10)).getCode());
    }
    void approve(){version.setReviewerName("外部审核人");version.setReviewedOn(LocalDate.now());version.setReviewEvidence("测试依据");version.setReviewRecordedBy(1L);version.setReviewRecordedAt(LocalDateTime.now());}
    KnowledgeSaveRequest content(){var r=new KnowledgeSaveRequest();r.setExpectedRevision(5L);r.setTitle("测试内容");r.setCategory("测试类别");r.setManifestations("虚构表现");r.setAssessmentGuide("虚构说明");r.setApplicability("测试适用范围");r.setSourceName("测试来源");r.setSourceUrl("https://example.org/source");return r;}
    KnowledgeReviewRequest review(){var r=new KnowledgeReviewRequest();r.setExpectedRevision(5L);r.setReviewerName("外部虚构审核人");r.setReviewedOn(LocalDate.now());r.setReviewEvidence("测试依据，不构成真实审核");return r;}
    KnowledgeStatusRequest status(boolean enabled){var r=new KnowledgeStatusRequest();r.setExpectedRevision(5L);r.setEnabled(enabled);return r;}
}
