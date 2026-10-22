package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.*;
import com.sms.dto.*;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.UserContext;
import com.sms.vo.KnowledgeArticleVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.net.URI;
import java.time.*;
import java.util.Objects;

@Service
public class AdminKnowledgeService {
    private final KnowledgeArticleMapper articles;
    private final KnowledgeVersionMapper versions;
    private final UserMapper users;
    private final AuditLogMapper logs;

    public AdminKnowledgeService(KnowledgeArticleMapper articles, KnowledgeVersionMapper versions,
                                 UserMapper users, AuditLogMapper logs) {
        this.articles=articles; this.versions=versions; this.users=users; this.logs=logs;
    }

    public Page<KnowledgeArticleVO> list(int page, int size, String keyword, Boolean enabled) {
        pageSize(page,size);
        if (keyword!=null && keyword.length()>80) throw new BizException(400,"搜索词最多 80 字");
        String search=keyword==null || keyword.isBlank() ? null : "%"+keyword.trim()
                .replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
        return articles.selectCurrentPage(new Page<>(page,size),search,enabled);
    }

    public KnowledgeArticleVO detail(Long id) {
        validId(id);
        var result=articles.selectCurrent(id);
        if (result==null) throw new BizException(ResultCode.NOT_FOUND);
        return result;
    }

    public Page<KnowledgeVersion> history(Long id, int page, int size) {
        pageSize(page,size); validId(id);
        if (articles.selectById(id)==null) throw new BizException(ResultCode.NOT_FOUND);
        return versions.selectPage(new Page<>(page,size),new LambdaQueryWrapper<KnowledgeVersion>()
                .eq(KnowledgeVersion::getArticleId,id).orderByDesc(KnowledgeVersion::getVersion));
    }

    @Transactional
    public KnowledgeArticleVO save(Long id, KnowledgeSaveRequest request) {
        lockAdministrator();
        KnowledgeVersion next=content(request);
        KnowledgeArticle article;
        if (id==null) {
            article=new KnowledgeArticle(); article.setCurrentVersion(1); article.setRevision(0L);
            article.setEnabled(false); article.setCreatedAt(LocalDateTime.now());
            article.setUpdatedAt(article.getCreatedAt()); articles.insert(article);
        } else {
            article=locked(id,request.getExpectedRevision());
            article.setCurrentVersion(article.getCurrentVersion()+1);
            article.setEnabled(false);
        }
        next.setArticleId(article.getId()); next.setVersion(article.getCurrentVersion());
        next.setCreatedBy(UserContext.getUserId()); next.setCreatedAt(LocalDateTime.now());
        versions.insert(next);
        if (id!=null) change(article);
        audit(id==null?"新增知识内容":"修订知识内容",article);
        return detail(article.getId());
    }

    @Transactional
    public KnowledgeArticleVO recordReview(Long id, KnowledgeReviewRequest request) {
        lockAdministrator();
        var article=locked(id,request.getExpectedRevision());
        var version=versions.selectVersion(id,article.getCurrentVersion());
        if (version.getReviewerName()!=null) throw new BizException(409,"本版本已记录审核；更正请保存新版本后重新登记");
        String name=text(request.getReviewerName(),80,"专业审核人");
        String evidence=text(request.getReviewEvidence(),500,"审核依据");
        if (request.getReviewedOn()==null || request.getReviewedOn().isAfter(LocalDate.now()))
            throw new BizException(400,"审核日期须为今天或之前");
        version.setReviewerName(name); version.setReviewedOn(request.getReviewedOn()); version.setReviewEvidence(evidence);
        version.setReviewRecordedBy(UserContext.getUserId()); version.setReviewRecordedAt(LocalDateTime.now());
        if (versions.recordReview(version)!=1) throw new BizException(409,"审核记录已变化，请刷新");
        change(article); audit("登记知识专业审核",article);
        return detail(id);
    }

    @Transactional
    public KnowledgeArticleVO setStatus(Long id, KnowledgeStatusRequest request) {
        lockAdministrator();
        var article=locked(id,request.getExpectedRevision());
        if (request.getEnabled()==null) throw new BizException(400,"请选择启用状态");
        var version=versions.selectVersion(id,article.getCurrentVersion());
        if (request.getEnabled() && (version.getReviewerName()==null || version.getReviewerName().isBlank()
                || version.getReviewedOn()==null || version.getReviewedOn().isAfter(LocalDate.now())
                || version.getReviewEvidence()==null || version.getReviewEvidence().isBlank()
                || version.getReviewRecordedBy()==null || version.getReviewRecordedAt()==null))
            throw new BizException(400,"当前版本未登记完整专业审核依据，不能启用");
        if (Objects.equals(article.getEnabled(),request.getEnabled())) return detail(id);
        article.setEnabled(request.getEnabled()); change(article);
        audit(request.getEnabled()?"启用知识内容":"停用知识内容",article);
        return detail(id);
    }

    private KnowledgeVersion content(KnowledgeSaveRequest input) {
        var result=new KnowledgeVersion();
        result.setTitle(text(input.getTitle(),120,"标题")); result.setCategory(text(input.getCategory(),80,"类别"));
        result.setManifestations(text(input.getManifestations(),5000,"常见表现"));
        result.setAssessmentGuide(text(input.getAssessmentGuide(),5000,"专业评估说明"));
        result.setApplicability(text(input.getApplicability(),1000,"适用范围"));
        result.setSourceName(text(input.getSourceName(),200,"来源名称"));
        result.setSourceUrl(text(input.getSourceUrl(),1000,"来源网址"));
        try {
            URI uri=new URI(result.getSourceUrl());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost()==null || uri.getUserInfo()!=null) throw new IllegalArgumentException();
        } catch (Exception exception) { throw new BizException(400,"来源网址须为不含账号密码的 HTTP(S) 完整网址"); }
        return result;
    }

    private KnowledgeArticle locked(Long id, Long expected) {
        validId(id);
        if (expected==null || expected<0) throw new BizException(400,"缺少有效修订号，请刷新后重试");
        var article=articles.selectForUpdate(id);
        if (article==null) throw new BizException(ResultCode.NOT_FOUND);
        if (!Objects.equals(expected,article.getRevision())) throw new BizException(409,"内容或审核状态已变化，请保留草稿并刷新核对");
        return article;
    }
    private void change(KnowledgeArticle article) {
        if (articles.change(article)!=1) throw new BizException(409,"内容已变化，请刷新核对");
    }
    private void lockAdministrator() {
        var ids=users.lockEnabledAdminIds();
        if (UserContext.getUserId()==null || !ids.contains(UserContext.getUserId())) throw new BizException(ResultCode.FORBIDDEN);
    }
    private void audit(String action, KnowledgeArticle article) {
        var log=new AuditLog(); log.setUserId(UserContext.getUserId()); log.setAction(action);
        log.setDetail("知识ID="+article.getId()+"；内容版本="+article.getCurrentVersion()+"；启用="+article.getEnabled());
        log.setCreatedAt(LocalDateTime.now()); logs.insert(log);
    }
    private String text(String value,int max,String name) {
        if (value==null || value.isBlank() || value.length()>max) throw new BizException(400,name+"须为 1–"+max+" 字");
        return value.trim();
    }
    private void validId(Long id) { if (id==null || id<1) throw new BizException(400,"知识 ID 不正确"); }
    private void pageSize(int page,int size) {
        if (page<1 || size<1 || size>50) throw new BizException(400,"页码须大于 0，每页 1–50 条");
    }
}
