package com.sms.service.student;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.entity.Assessment;
import com.sms.entity.ScaleRecord;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.vo.AssessmentVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class AssessmentService {

    private final AssessmentMapper assessmentMapper;
    private final ScaleRecordMapper scaleRecordMapper;
    private final EncryptionKeys encryptionKeys;

    public AssessmentService(AssessmentMapper assessmentMapper, ScaleRecordMapper scaleRecordMapper,
                             EncryptionKeys encryptionKeys) {
        this.assessmentMapper = assessmentMapper;
        this.scaleRecordMapper = scaleRecordMapper;
        this.encryptionKeys = encryptionKeys;
    }

    /**
     * 分页查询评估记录。
     * @param userId 用户ID
     * @param page   页码（从1开始）
     * @param size   每页条数
     */
    public Page<AssessmentVO> list(Long userId, int page, int size) {
        if (page < 1 || size < 1 || size > 50) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "页码须大于等于 1，每页条数须在 1-50 之间");
        }
        Page<Assessment> p = new Page<>(page, size);
        assessmentMapper.selectPage(p, new LambdaQueryWrapper<Assessment>()
                .eq(Assessment::getUserId, userId)
                .orderByDesc(Assessment::getId));

        Page<AssessmentVO> voPage = new Page<>(p.getCurrent(), p.getSize(), p.getTotal());
        List<AssessmentVO> vos = new ArrayList<>(p.getRecords().size());
        for (Assessment a : p.getRecords()) {
            vos.add(toVO(a));
        }
        voPage.setRecords(vos);
        return voPage;
    }

    public AssessmentVO latest(Long userId) {
        Page<Assessment> page = new Page<>(1, 1);
        LambdaQueryWrapper<Assessment> wrapper = new LambdaQueryWrapper<Assessment>()
                .eq(Assessment::getUserId, userId)
                .orderByDesc(Assessment::getId);
        assessmentMapper.selectPage(page, wrapper);
        List<Assessment> records = page.getRecords();
        return records.isEmpty() ? null : toVO(records.get(0));
    }

    public AssessmentVO get(Long userId, Long id) {
        Assessment a = assessmentMapper.selectById(id);
        if (a == null || !a.getUserId().equals(userId)) {
            throw new BizException(ResultCode.NOT_FOUND);
        }
        return toVO(a);
    }

    private AssessmentVO toVO(Assessment a) {
        a.setAiSummary(readText(a.getAiSummary(), a.getUserId()));
        a.setAiSuggestion(readText(a.getAiSuggestion(), a.getUserId()));
        ScaleRecord r = a.getScaleRecordId() == null ? null : scaleRecordMapper.selectById(a.getScaleRecordId());
        ScaleRecord other = a.getOtherScaleRecordId() == null ? null
                : scaleRecordMapper.selectById(a.getOtherScaleRecordId());
        return AssessmentViewFactory.create(a, r, other);
    }

    private String readText(String stored, Long userId) {
        try {
            return encryptionKeys.decryptForUser(stored, userId);
        } catch (EncryptionUtil.DecryptionException e) {
            log.warn("评估文本解密失败");
            return "「此内容无法解密，可能使用了不同的加密密钥」";
        }
    }
}
