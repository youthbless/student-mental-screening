package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.entity.Assessment;
import com.sms.entity.ScaleRecord;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.vo.AssessmentVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AssessmentService {

    private final AssessmentMapper assessmentMapper;
    private final ScaleRecordMapper scaleRecordMapper;

    public AssessmentService(AssessmentMapper assessmentMapper, ScaleRecordMapper scaleRecordMapper) {
        this.assessmentMapper = assessmentMapper;
        this.scaleRecordMapper = scaleRecordMapper;
    }

    /**
     * 分页查询评估记录。
     * @param userId 用户ID
     * @param page   页码（从1开始）
     * @param size   每页条数
     */
    public Page<AssessmentVO> list(Long userId, int page, int size) {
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
        ScaleRecord r = a.getScaleRecordId() == null ? null : scaleRecordMapper.selectById(a.getScaleRecordId());
        AssessmentVO vo = new AssessmentVO();
        vo.setId(a.getId());
        vo.setScaleType(r == null ? null : r.getScaleType());
        vo.setTotalScore(r == null ? null : r.getTotalScore());
        vo.setSeverity(r == null ? null : r.getSeverity());
        vo.setAiSummary(a.getAiSummary());
        vo.setAiSuggestion(a.getAiSuggestion());
        vo.setRiskLevel(a.getRiskLevel());
        vo.setCreatedAt(a.getCreatedAt());
        return vo;
    }
}
