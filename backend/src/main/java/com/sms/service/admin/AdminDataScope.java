package com.sms.service.admin;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.mapper.UserMapper;
import com.sms.security.UserContext;
import org.springframework.stereotype.Component;

import java.util.List;

/** 管理员写操作的统一入口。所有写入均先锁管理员，再锁账号、班级、知识内容或求助资源。 */
@Component
public class AdminDataScope {
    private final UserMapper users;

    public AdminDataScope(UserMapper users) {
        this.users = users;
    }

    /**
     * 先锁定全部启用的管理员账号，再确认当前操作者位列其中。
     * 返回被锁定的管理员 ID，供“至少保留一个启用的管理员”校验使用。
     */
    public List<Long> lockAdministrator() {
        var ids = users.lockEnabledAdminIds();
        if (UserContext.getUserId() == null || !ids.contains(UserContext.getUserId())) {
            throw new BizException(ResultCode.FORBIDDEN);
        }
        return ids;
    }
}
