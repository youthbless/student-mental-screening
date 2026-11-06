package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sms.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    // 所有账号维护操作先按固定顺序锁住可用管理员，防止并发停用最后的管理员。
    @Select("SELECT id FROM sys_user WHERE role = 'ADMIN' AND enabled = 1 ORDER BY id FOR UPDATE")
    List<Long> lockEnabledAdminIds();

    @Select("SELECT * FROM sys_user WHERE id = #{id} FOR UPDATE")
    User selectForUpdate(@Param("id") Long id);

    /** 登出只递增会话版本，不回写密码、角色、启停或其他列。 */
    @Update("UPDATE sys_user SET token_version = token_version + 1 WHERE id = #{id}")
    int incrementTokenVersion(@Param("id") Long id);
}
