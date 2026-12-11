package com.sms.service.shared;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.entity.ConsentRecord;
import com.sms.mapper.ConsentRecordMapper;
import com.sms.mapper.ScreeningIntakeMapper;
import com.sms.mapper.UserMapper;
import com.sms.vo.ConsentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ConsentService {

    public static final String VERSION = "2.0";

    private final ConsentRecordMapper consentRecordMapper;
    private final UserMapper users;
    private final ScreeningIntakeMapper intakes;

    public ConsentService(ConsentRecordMapper consentRecordMapper,UserMapper users,ScreeningIntakeMapper intakes) {
        this.consentRecordMapper = consentRecordMapper;
        this.users=users; this.intakes=intakes;
    }

    public ConsentVO latest(Long userId) {
        ConsentRecord r = consentRecordMapper.selectOne(new LambdaQueryWrapper<ConsentRecord>()
                .eq(ConsentRecord::getUserId, userId)
                .orderByDesc(ConsentRecord::getId)
                .last("LIMIT 1"));
        ConsentVO vo = new ConsentVO();
        vo.setVersion(VERSION);
        vo.setAgreed(r != null && VERSION.equals(r.getVersion()) && Boolean.TRUE.equals(r.getAgreed()));
        vo.setAgreedAt(r == null ? null : r.getAgreedAt());
        return vo;
    }

    @Transactional
    public void agree(Long userId) {
        users.selectForUpdate(userId);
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

    public void requireAgreed(Long userId) {
        if (!hasAgreed(userId)) {
            throw new BizException(ResultCode.CONSENT_REQUIRED);
        }
    }

    /**
     * 撤回知情同意。插入一条 agreed=false 的记录。
     */
    @Transactional
    public void withdraw(Long userId) {
        users.selectForUpdate(userId);
        ConsentRecord r = new ConsentRecord();
        r.setUserId(userId);
        r.setVersion(VERSION);
        r.setAgreed(false);
        r.setAgreedAt(LocalDateTime.now());
        consentRecordMapper.insert(r);
        intakes.revokeSharing(userId);
    }
}

