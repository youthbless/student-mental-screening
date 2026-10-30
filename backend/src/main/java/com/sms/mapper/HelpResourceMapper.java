package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.entity.HelpResource;
import com.sms.vo.HelpResourceVO;
import org.apache.ibatis.annotations.*;

@Mapper
public interface HelpResourceMapper extends BaseMapper<HelpResource> {
    @Select("""
        <script>
        SELECT * FROM help_resource
        <where>
          <if test="keyword != null">(resource_name LIKE #{keyword} OR contact LIKE #{keyword})</if>
          <if test="enabled != null">AND enabled=#{enabled}</if>
        </where>
        ORDER BY id DESC
        </script>
        """)
    Page<HelpResource> selectAdminPage(Page<HelpResource> page,@Param("keyword") String keyword,@Param("enabled") Boolean enabled);

    @Select("""
        SELECT id, resource_name, contact, description, verified_on FROM help_resource
        WHERE enabled=1 AND verified_on IS NOT NULL AND verified_on <= CURRENT_DATE
          AND verification_basis IS NOT NULL AND TRIM(verification_basis) != ''
          AND verified_by IS NOT NULL AND verified_at IS NOT NULL
        ORDER BY id DESC
        """)
    Page<HelpResourceVO> selectStudentPage(Page<HelpResourceVO> page);

    @Select("SELECT * FROM help_resource WHERE id=#{id} FOR UPDATE")
    HelpResource selectForUpdate(@Param("id") Long id);

    @Update("""
        UPDATE help_resource SET resource_name=#{resourceName}, contact=#{contact}, description=#{description},
          enabled=0, verification_basis=NULL, verified_on=NULL, verified_by=NULL, verified_at=NULL,
          revision=revision+1, updated_at=CURRENT_TIMESTAMP
        WHERE id=#{id} AND revision=#{revision}
        """)
    int revise(HelpResource resource);

    @Update("""
        UPDATE help_resource SET enabled=#{enabled}, verification_basis=#{verificationBasis},
          verified_on=#{verifiedOn}, verified_by=#{verifiedBy}, verified_at=#{verifiedAt},
          revision=revision+1, updated_at=CURRENT_TIMESTAMP
        WHERE id=#{id} AND revision=#{revision}
        """)
    int changeStatus(HelpResource resource);
}
