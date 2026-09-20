package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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

    public List<AssessmentVO> list(Long userId) {
        List<Assessment> list = assessmentMapper.selectList(new LambdaQueryWrapper<Assessment>()
                .eq(Assessment::getUserId, userId)
                .orderByDesc(Assessment::getId));
        List<AssessmentVO> result = new ArrayList<>(list.size());
        for (Assessment a : list) {
            result.add(toVO(a));
        }
        return result;
    }

    public AssessmentVO latest(Long userId) {
        Assessment a = assessmentMapper.selectOne(new LambdaQueryWrapper<Assessment>()
                .eq(Assessment::getUserId, userId)
                .orderByDesc(Assessment::getId)
                .last("LIMIT 1"));
        return a == null ? null : toVO(a);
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
