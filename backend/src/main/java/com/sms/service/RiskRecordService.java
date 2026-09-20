package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.DesensitizeUtil;
import com.sms.common.ResultCode;
import com.sms.entity.RiskRecord;
import com.sms.entity.User;
import com.sms.mapper.RiskRecordMapper;
import com.sms.mapper.UserMapper;
import com.sms.security.UserContext;
import com.sms.vo.RiskRecordVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class RiskRecordService {

    private final RiskRecordMapper riskRecordMapper;
    private final UserMapper userMapper;

    public RiskRecordService(RiskRecordMapper riskRecordMapper, UserMapper userMapper) {
        this.riskRecordMapper = riskRecordMapper;
        this.userMapper = userMapper;
    }

    public List<RiskRecordVO> list(String status) {
        LambdaQueryWrapper<RiskRecord> qw = new LambdaQueryWrapper<RiskRecord>()
                .orderByDesc(RiskRecord::getCreatedAt);
        if (StringUtils.hasText(status)) {
            qw.eq(RiskRecord::getStatus, status);
        }
        List<RiskRecord> list = riskRecordMapper.selectList(qw);
        List<RiskRecordVO> result = new ArrayList<>(list.size());
        for (RiskRecord r : list) {
            result.add(toVO(r));
        }
        return result;
    }

    public void review(Long id, String remark) {
        RiskRecord r = riskRecordMapper.selectById(id);
        if (r == null) {
            throw new BizException(ResultCode.NOT_FOUND);
        }
        r.setStatus("REVIEWED");
        r.setReviewerId(UserContext.getUserId());
        r.setReviewRemark(remark);
        r.setReviewedAt(LocalDateTime.now());
        riskRecordMapper.updateById(r);
    }

    private RiskRecordVO toVO(RiskRecord r) {
        RiskRecordVO vo = new RiskRecordVO();
        vo.setId(r.getId());
        vo.setUserId(r.getUserId());
        User student = userMapper.selectById(r.getUserId());
        if (student != null) {
            vo.setRealName(DesensitizeUtil.maskName(student.getRealName()));
            vo.setStudentNo(student.getStudentNo());
        }
        vo.setLevel(r.getLevel());
        vo.setReason(r.getReason());
        vo.setStatus(r.getStatus());
        vo.setReviewRemark(r.getReviewRemark());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setReviewedAt(r.getReviewedAt());
        if (r.getReviewerId() != null) {
            User reviewer = userMapper.selectById(r.getReviewerId());
            vo.setReviewerName(reviewer == null ? null : DesensitizeUtil.maskName(reviewer.getRealName()));
        }
        return vo;
    }
}
