package com.sms.controller;

import com.sms.common.BizException;
import com.sms.common.Result;
import com.sms.common.ResultCode;
import com.sms.security.UserContext;
import com.sms.security.RequireRole;
import com.sms.service.shared.ConsentService;
import com.sms.vo.ConsentVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/consent")
@RequireRole({"STUDENT"})
public class ConsentController {

    private final ConsentService consentService;

    public ConsentController(ConsentService consentService) {
        this.consentService = consentService;
    }

    @GetMapping("/latest")
    public Result<ConsentVO> latest() {
        return Result.success(consentService.latest(UserContext.getUserId()));
    }

    @PostMapping("/agree")
    public Result<Void> agree() {
        consentService.agree(UserContext.getUserId());
        return Result.success();
    }

    @PostMapping("/withdraw")
    public Result<Void> withdraw() {
        // 已同意的用户才能撤回
        if (!consentService.hasAgreed(UserContext.getUserId())) {
            throw new BizException(ResultCode.BAD_REQUEST);
        }
        consentService.withdraw(UserContext.getUserId());
        return Result.success();
    }
}
