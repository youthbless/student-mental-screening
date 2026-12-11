package com.sms.service.admin;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.*;
import com.sms.utils.SqlLike;
import com.sms.dto.AdminAuditLogQuery;
import com.sms.mapper.AuditLogMapper;
import com.sms.mapper.projection.AdminAuditLogRow;
import com.sms.vo.AdminAuditLogVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.LocalDate;
import java.util.List;

@Service
public class AdminAuditLogService {
    private final AuditLogMapper logs;
    public AdminAuditLogService(AuditLogMapper logs){this.logs=logs;}
    public List<String> actions(){return AdminAuditActions.values();}

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Page<AdminAuditLogVO> list(AdminAuditLogQuery query) {
        validate(query);
        String search = SqlLike.contains(query.getOperatorKeyword());
        String action=query.getAction();query.setAction(action==null||action.isBlank()?null:action.trim());
        var data=logs.selectAdminPage(new Page<>(query.getPage(),query.getSize()),query,search,actions());
        var result=new Page<AdminAuditLogVO>(data.getCurrent(),data.getSize(),data.getTotal());
        result.setRecords(data.getRecords().stream().map(this::view).toList());
        return result;
    }
    private AdminAuditLogVO view(AdminAuditLogRow row) {
        var result=new AdminAuditLogVO();result.setId(row.getId());result.setUserId(row.getUserId());
        result.setOperatorUsername(row.getOperatorUsername());result.setOperatorRealName(row.getOperatorRealName());
        result.setOperatorExists(row.getOperatorExists());result.setAction(row.getAction());result.setCreatedAt(row.getCreatedAt());
        String type=AdminAuditActions.type(row.getAction());result.setTargetType(type);
        result.setTargetId(switch(type){case "ACCOUNT"->row.getAccountTarget();case "CLASS"->row.getClassTarget();
            case "KNOWLEDGE"->row.getKnowledgeTarget();case "RESOURCE"->row.getResourceTarget();default->null;});
        if("KNOWLEDGE".equals(type)){result.setContentVersion(row.getContentVersion());result.setEnabled(row.getEnabled());}
        if("RESOURCE".equals(type)){result.setRevision(row.getRevision());result.setEnabled(row.getEnabled());}
        return result;
    }
    private void validate(AdminAuditLogQuery query) {
        if(query.getAction()!=null&&!query.getAction().isBlank()&&AdminAuditActions.type(query.getAction().trim())==null)
            throw new BizException(400,"操作类型不在管理员日志范围内");
        checkDate(query.getStartDate());checkDate(query.getEndDate());
        if(query.getStartDate()!=null&&query.getEndDate()!=null&&query.getStartDate().isAfter(query.getEndDate()))
            throw new BizException(400,"开始日期不能晚于结束日期");
    }
    private void checkDate(LocalDate date){if(date!=null&&(date.getYear()<1000||date.getYear()>9999))throw new BizException(400,"日期年份须为 1000–9999");}
}
