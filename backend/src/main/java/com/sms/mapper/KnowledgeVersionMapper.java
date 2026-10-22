package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sms.entity.KnowledgeVersion;
import org.apache.ibatis.annotations.*;

@Mapper
public interface KnowledgeVersionMapper extends BaseMapper<KnowledgeVersion> {
    @Select("SELECT * FROM knowledge_version WHERE article_id=#{articleId} AND version=#{version}")
    KnowledgeVersion selectVersion(@Param("articleId") Long articleId, @Param("version") Integer version);

    // 审核只允许为当前版本补录一次，旧正文及已录审核不覆盖。
    @Update("""
        UPDATE knowledge_version SET reviewer_name=#{reviewerName}, reviewed_on=#{reviewedOn},
          review_evidence=#{reviewEvidence}, review_recorded_by=#{reviewRecordedBy},
          review_recorded_at=#{reviewRecordedAt}
        WHERE id=#{id} AND reviewer_name IS NULL
        """)
    int recordReview(KnowledgeVersion version);
}
