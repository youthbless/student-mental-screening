package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.sms.service.shared.RiskEngine;
import com.sms.service.shared.ScreeningTaskService;
import com.sms.common.*;
import com.sms.common.enums.IntakeDuration;
import com.sms.common.enums.IntakeHelpSeeking;
import com.sms.common.enums.IntakeImpact;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.dto.ScreeningIntakeRequest;
import com.sms.entity.*;
import com.sms.mapper.*;
import com.sms.vo.ScreeningIntakeVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ScreeningIntakeService {
    private final ScreeningIntakeMapper intakes;
    private final ScreeningTaskService tasks;
    private final StudentDataScope scope;
    private final ConsentService consent;
    private final EncryptionKeys keys;

    public ScreeningIntakeService(ScreeningIntakeMapper intakes,ScreeningTaskService tasks,StudentDataScope scope,
            ConsentService consent, EncryptionKeys keys) {
        this.intakes=intakes; this.tasks=tasks; this.scope=scope; this.consent=consent;
        this.keys=keys;
    }

    public ScreeningIntakeVO get(Long userId,Long taskId) {
        consent.requireAgreed(userId);
        var task=tasks.studentTask(userId,taskId);
        var row=intakes.selectById(task.getBatchId());
        if (row!=null && !Objects.equals(row.getUserId(),userId)) throw new BizException(ResultCode.NOT_FOUND);
        return view(row,task.getSubmittedCount()>0);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ScreeningIntakeVO save(Long userId,Long taskId,ScreeningIntakeRequest req) {
        scope.lockStudent(userId); consent.requireAgreed(userId);
        var task=tasks.studentTask(userId,taskId); tasks.requireOpen(userId,task.getBatchId());
        ScreeningIntake existing=intakes.selectById(task.getBatchId());
        if (existing!=null && !Objects.equals(existing.getUserId(),userId)) throw new BizException(ResultCode.NOT_FOUND);
        // 升级前已完成第一份的轮次可首次补录；一旦用于新报告，原始补充信息不可再修改。
        if (existing!=null && task.getSubmittedCount()>0) throw new BizException(409,"本轮信息已用于报告，不能修改；共享授权可单独撤回");
        if (!Boolean.TRUE.equals(req.getAdultConfirmed())) throw new BizException(400,"本版成人初筛仅适用于自我确认年满 18 周岁的学生；求助资源仍可查看");
        if (req.getShareSummary()==null || (req.getNarrative()!=null && req.getNarrative().length()>500)) throw new BizException(400,"补充信息格式不正确");
        ScreeningIntake row=new ScreeningIntake(); row.setBatchId(task.getBatchId()); row.setTaskId(taskId); row.setUserId(userId);
        // 请求未带自述字段时保留已存内容，避免只改其他选项就把自述清空；显式传空串仍表示清空。
        if (req.getNarrative()==null) {
            row.setNarrative(existing==null?null:existing.getNarrative());
        } else {
            String text=req.getNarrative().trim();
            row.setNarrative(text.isEmpty()?null:keys.encryptForUser(text,userId));
        }
        row.setDuration(choice(req.getDuration(), IntakeDuration.class)); row.setImpact(choice(req.getImpact(), IntakeImpact.class));
        row.setHelpSeeking(choice(req.getHelpSeeking(), IntakeHelpSeeking.class)); row.setAdultConfirmed(true); row.setShareSummary(req.getShareSummary());
        row.setRuleVersion(RiskEngine.VERSION); row.setCreatedAt(existing==null?LocalDateTime.now():existing.getCreatedAt());
        row.setUpdatedAt(LocalDateTime.now());
        if (existing==null) intakes.insert(row); else intakes.updateById(row);
        return view(row,task.getSubmittedCount()>0);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void sharing(Long userId,Long taskId,Boolean share) {
        if (share==null) throw new BizException(400,"请选择是否共享摘要");
        scope.lockStudent(userId);
        if (share) consent.requireAgreed(userId);
        var task=tasks.studentTask(userId,taskId);
        var row=intakes.selectById(task.getBatchId());
        if (row==null || !Objects.equals(row.getUserId(),userId)) throw new BizException(ResultCode.NOT_FOUND);
        row.setShareSummary(share); row.setUpdatedAt(LocalDateTime.now()); intakes.updateById(row);
    }

    /** 调用方已经锁住学生并复核同意和任务归属；不解密自述即可评分。 */
    public ScreeningIntake requireSaved(Long userId,String batchId) {
        var row=intakes.selectById(batchId);
        if (row==null || !Objects.equals(row.getUserId(),userId) || !Boolean.TRUE.equals(row.getAdultConfirmed()))
            throw new BizException(400,"请先保存本任务的初筛补充信息并确认成人适用范围");
        return row;
    }

    /** 可选项由枚举定义；未填写时记为 NOT_PROVIDED，表示该信息未知。 */
    private String choice(String value,Class<? extends Enum<?>> options) {
        if (value==null || value.isBlank()) return "NOT_PROVIDED";
        boolean known=Arrays.stream(options.getEnumConstants()).anyMatch(option->option.name().equals(value));
        if (!known) throw new BizException(400,"补充信息选项不正确");
        return value;
    }
    private String narrativeOf(ScreeningIntake row) {
        if (row==null || row.getNarrative()==null) return "";
        try {
            return keys.decryptForUser(row.getNarrative(), row.getUserId());
        } catch (EncryptionUtil.DecryptionException e) {
            throw new BizException(500,"补充信息无法解密，请联系管理员核对加密密钥");
        }
    }
    private ScreeningIntakeVO view(ScreeningIntake row,boolean locked) {
        var vo=new ScreeningIntakeVO(); vo.setLocked(locked); vo.setSaved(row!=null);
        vo.setNarrative(narrativeOf(row));
        vo.setDuration(row==null?"NOT_PROVIDED":row.getDuration()); vo.setImpact(row==null?"NOT_PROVIDED":row.getImpact());
        vo.setHelpSeeking(row==null?"NOT_PROVIDED":row.getHelpSeeking()); vo.setShareSummary(row!=null && Boolean.TRUE.equals(row.getShareSummary()));
        vo.setAdultConfirmed(row!=null && Boolean.TRUE.equals(row.getAdultConfirmed())); vo.setRuleVersion(row==null?RiskEngine.VERSION:row.getRuleVersion());
        return vo;
    }
}
