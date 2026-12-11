package com.sms.service.shared;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import java.nio.charset.StandardCharsets;

public final class AccountPassword {
    private AccountPassword() {}

    public static void validate(String password) {
        if (password == null || password.isBlank() || password.length() < 8 || password.length() > 64
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "密码须为 8–64 个字符，UTF-8 编码不超过 72 字节");
        }
    }
}
