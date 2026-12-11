package com.sms.service.admin;

import com.sms.service.shared.AuditLogWriter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.*;
import com.sms.utils.PageParams;
import com.sms.utils.SqlLike;
import com.sms.dto.*;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.security.UserContext;
import com.sms.vo.HelpResourceVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.time.*;
import java.util.Objects;

@Service
public class HelpResourceService {
    private final HelpResourceMapper resources;
    private final AdminDataScope scope;
    private final AuditLogWriter auditLogs;

    public HelpResourceService(HelpResourceMapper resources, AdminDataScope scope, AuditLogWriter auditLogs) {
        this.resources=resources;this.scope=scope;this.auditLogs=auditLogs;
    }
    public Page<HelpResource> list(int page,int size,String keyword,Boolean enabled) {
        PageParams.validate(page, size);
        if (keyword!=null && keyword.length()>80) throw new BizException(400,"搜索词最多 80 字");
        String search = SqlLike.contains(keyword);
        return resources.selectAdminPage(new Page<>(page,size),search,enabled);
    }
    public HelpResource detail(Long id) {
        validateId(id);var row=resources.selectById(id);
        if(row==null)throw new BizException(ResultCode.NOT_FOUND);
        return row;
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Page<HelpResourceVO> studentList(int page,int size) {
        PageParams.validate(page, size);
        // 求助目录不读取同意、班级、任务、报告或聊天；角色由 Controller 约束。
        return resources.selectStudentPage(new Page<>(page,size));
    }
    @Transactional
    public HelpResource save(Long id,HelpResourceSaveRequest request) {
        scope.lockAdministrator();
        String name=request.getResourceName().trim();
        String contact=request.getContact().trim();
        String description=request.getDescription().trim();
        HelpResource row;
        if(id==null) {
            row=new HelpResource();row.setResourceName(name);row.setContact(contact);row.setDescription(description);
            row.setEnabled(false);row.setRevision(0L);row.setCreatedAt(LocalDateTime.now());row.setUpdatedAt(row.getCreatedAt());
            resources.insert(row);
        } else {
            row=locked(id,request.getExpectedRevision());row.setResourceName(name);row.setContact(contact);row.setDescription(description);
            if(resources.revise(row)!=1)throw conflict();
        }
        auditLogs.write(UserContext.getUserId(),id==null?"新增求助资源":"修订求助资源",
                "资源ID="+row.getId()+"；修订号="+(id==null?0:row.getRevision()+1)+"；启用=false");
        return detail(row.getId());
    }
    @Transactional
    public HelpResource setStatus(Long id,HelpResourceStatusRequest request) {
        scope.lockAdministrator();var row=locked(id,request.getExpectedRevision());
        if(Objects.equals(row.getEnabled(),request.getEnabled()))return row;
        if(request.getEnabled()) {
            String basis=request.getVerificationBasis();
            if(basis==null || basis.isBlank())throw new BizException(400,"启用前须填写来源或校内确认依据");
            if(request.getVerifiedOn()==null)
                throw new BizException(400,"启用前须填写今天或之前的核对日期");
            row.setVerificationBasis(basis.trim());row.setVerifiedOn(request.getVerifiedOn());
            row.setVerifiedBy(UserContext.getUserId());row.setVerifiedAt(LocalDateTime.now());
        }
        row.setEnabled(request.getEnabled());
        if(resources.changeStatus(row)!=1)throw conflict();
        auditLogs.write(UserContext.getUserId(),request.getEnabled()?"启用求助资源":"停用求助资源",
                "资源ID="+id+"；修订号="+(row.getRevision()+1)+"；启用="+row.getEnabled());
        return detail(id);
    }
    private HelpResource locked(Long id,Long expected) {
        validateId(id);
        if(expected==null || expected<0)throw new BizException(400,"缺少有效修订号，请刷新");
        var row=resources.selectForUpdate(id);
        if(row==null)throw new BizException(ResultCode.NOT_FOUND);
        if(!Objects.equals(expected,row.getRevision()))throw conflict();
        return row;
    }
    private BizException conflict(){return new BizException(409,"资源或启用状态已变化，请保留草稿并重新读取核对");}
    private void validateId(Long id){if(id==null || id<1)throw new BizException(400,"资源 ID 不正确");}
}
