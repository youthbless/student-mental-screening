package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sms.entity.AuditLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.dto.AdminAuditLogQuery;
import com.sms.mapper.projection.AdminAuditLogRow;
import java.util.List;

@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLog> {
    @Select("""
        <script>
        SELECT l.id, l.user_id, l.action, l.created_at,
          u.username AS operator_username, u.real_name AS operator_real_name,
          (u.id IS NOT NULL) AS operator_exists,
          SUBSTRING_INDEX(SUBSTRING_INDEX(REGEXP_SUBSTR(l.detail,'^目标账号ID=[1-9][0-9]{0,18}；'),'=',-1),'；',1) AS account_target,
          SUBSTRING_INDEX(SUBSTRING_INDEX(REGEXP_SUBSTR(l.detail,'^班级ID=[1-9][0-9]{0,18}；'),'=',-1),'；',1) AS class_target,
          SUBSTRING_INDEX(SUBSTRING_INDEX(REGEXP_SUBSTR(l.detail,'^知识ID=[1-9][0-9]{0,18}；'),'=',-1),'；',1) AS knowledge_target,
          SUBSTRING_INDEX(SUBSTRING_INDEX(REGEXP_SUBSTR(l.detail,'^资源ID=[1-9][0-9]{0,18}；'),'=',-1),'；',1) AS resource_target,
          SUBSTRING_INDEX(SUBSTRING_INDEX(REGEXP_SUBSTR(l.detail,'；内容版本=[1-9][0-9]{0,8}；'),'=',-1),'；',1) AS content_version,
          SUBSTRING_INDEX(SUBSTRING_INDEX(REGEXP_SUBSTR(l.detail,'；修订号=[0-9]{1,19}；'),'=',-1),'；',1) AS revision,
          CASE WHEN REGEXP_SUBSTR(l.detail,'；启用=(true|false)$')='；启用=true' THEN 1
               WHEN REGEXP_SUBSTR(l.detail,'；启用=(true|false)$')='；启用=false' THEN 0 ELSE NULL END AS enabled
        FROM audit_log l LEFT JOIN sys_user u ON u.id=l.user_id
        WHERE BINARY l.action IN
          <foreach collection="actions" item="item" open="(" separator="," close=")">#{item}</foreach>
          <if test="query.operatorId != null">AND l.user_id=#{query.operatorId}</if>
          <if test="keyword != null">AND (u.username LIKE #{keyword} OR u.real_name LIKE #{keyword})</if>
          <if test="query.action != null">AND l.action=#{query.action}</if>
          <if test="query.startDate != null">AND l.created_at &gt;= #{query.startDate}</if>
          <if test="query.endDate != null">AND l.created_at &lt;= CONCAT(#{query.endDate}, ' 23:59:59')</if>
        ORDER BY l.created_at DESC, l.id DESC
        </script>
        """)
    Page<AdminAuditLogRow> selectAdminPage(Page<AdminAuditLogRow> page,@Param("query") AdminAuditLogQuery query,
            @Param("keyword") String keyword,@Param("actions") List<String> actions);
}
