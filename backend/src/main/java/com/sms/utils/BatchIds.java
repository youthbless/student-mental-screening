package com.sms.utils;

import com.sms.common.BizException;
import com.sms.common.ResultCode;

import java.util.UUID;

public final class BatchIds {
    private BatchIds() {
    }

    /** 按标准 UUID 格式校验批次 ID，并统一为小写写法；同一批次因此只有一种表示。 */
    public static String normalize(String batchId) {
        if (batchId == null || !batchId.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "筛查批次格式不正确");
        }
        return UUID.fromString(batchId).toString();
    }
}
