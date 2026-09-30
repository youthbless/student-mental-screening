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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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

        // 批量查询用户，避免 N+1
        Set<Long> userIds = list.stream()
                .map(RiskRecord::getUserId)
                .collect(Collectors.toSet());
        Set<Long> reviewerIds = list.stream()
                .map(RiskRecord::getReviewerId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        userIds.addAll(reviewerIds);

        Map<Long, User> userMap = batchGetUsers(userIds);

        List<RiskRecordVO> result = new ArrayList<>(list.size());
        for (RiskRecord r : list) {
            result.add(toVO(r, userMap));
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

    /**
     * 批量查询用户，返回 userId -> User 的 Map
     */
    private Map<Long, User> batchGetUsers(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<User> users = userMapper.selectBatchIds(userIds);
        Map<Long, User> map = new HashMap<>(users.size());
        for (User u : users) {
            map.put(u.getId(), u);
        }
        return map;
    }

    private RiskRecordVO toVO(RiskRecord r, Map<Long, User> userMap) {
        RiskRecordVO vo = new RiskRecordVO();
        vo.setId(r.getId());
        vo.setUserId(r.getUserId());
        User student = userMap.get(r.getUserId());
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
            User reviewer = userMap.get(r.getReviewerId());
            vo.setReviewerName(reviewer == null ? null : DesensitizeUtil.maskName(reviewer.getRealName()));
        }
        return vo;
    }
}
