package com.sms.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.entity.ConsentRecord;
import com.sms.mapper.ConsentRecordMapper;
import com.sms.vo.ConsentVO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class ConsentService {

    public static final String VERSION = "1.0";

    private final ConsentRecordMapper consentRecordMapper;

    public ConsentService(ConsentRecordMapper consentRecordMapper) {
        this.consentRecordMapper = consentRecordMapper;
    }

    public ConsentVO latest(Long userId) {
        ConsentRecord r = consentRecordMapper.selectOne(new LambdaQueryWrapper<ConsentRecord>()
                .eq(ConsentRecord::getUserId, userId)
                .orderByDesc(ConsentRecord::getId)
                .last("LIMIT 1"));
        ConsentVO vo = new ConsentVO();
        vo.setVersion(VERSION);
        vo.setAgreed(r != null && Boolean.TRUE.equals(r.getAgreed()));
        vo.setAgreedAt(r == null ? null : r.getAgreedAt());
        return vo;
    }

    public void agree(Long userId) {
        if (hasAgreed(userId)) {
            throw new BizException(ResultCode.CONSENT_ALREADY);
        }
        ConsentRecord r = new ConsentRecord();
        r.setUserId(userId);
        r.setVersion(VERSION);
        r.setAgreed(true);
        r.setAgreedAt(LocalDateTime.now());
        consentRecordMapper.insert(r);
    }

    public boolean hasAgreed(Long userId) {
        return Boolean.TRUE.equals(latest(userId).getAgreed());
    }

    /**
     * 撤回知情同意。插入一条 agreed=false 的记录。
     */
    public void withdraw(Long userId) {
        ConsentRecord r = new ConsentRecord();
        r.setUserId(userId);
        r.setVersion(VERSION);
        r.setAgreed(false);
        r.setAgreedAt(LocalDateTime.now());
        consentRecordMapper.insert(r);
    }
}

