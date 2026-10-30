package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.entity.KnowledgeArticle;
import com.sms.vo.KnowledgeArticleVO;
import com.sms.vo.KnowledgeEntryVO;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface KnowledgeArticleMapper extends BaseMapper<KnowledgeArticle> {
    String SUMMARY = """
        SELECT a.id, a.current_version, a.revision, a.enabled, a.created_at, a.updated_at,
               v.title, v.category, v.source_name, v.source_url, v.reviewer_name, v.reviewed_on,
               v.created_by, v.review_recorded_by, v.review_recorded_at
        """;
    String JOIN_CURRENT = """
        FROM knowledge_article a JOIN knowledge_version v
          ON v.article_id=a.id AND v.version=a.current_version
        """;
    String PUBLIC_SUMMARY = """
        SELECT a.id AS article_id, v.version, v.title, v.category, v.manifestations,
               v.assessment_guide, v.applicability, v.source_name, v.source_url,
               v.reviewer_name, v.reviewed_on
        """;
    String PUBLIC_JOIN = """
        FROM knowledge_article a JOIN knowledge_version v
          ON v.article_id=a.id AND v.version=a.current_version
        WHERE a.enabled=1
          AND v.reviewer_name IS NOT NULL AND TRIM(v.reviewer_name) != ''
          AND v.reviewed_on IS NOT NULL
          AND v.review_evidence IS NOT NULL AND TRIM(v.review_evidence) != ''
          AND v.review_recorded_by IS NOT NULL
          AND v.review_recorded_at IS NOT NULL
        """;

    @Select("<script>" + SUMMARY + JOIN_CURRENT + """
        <where>
          <if test="keyword != null">(v.title LIKE #{keyword} OR v.category LIKE #{keyword})</if>
          <if test="enabled != null">AND a.enabled=#{enabled}</if>
        </where>
        ORDER BY a.id DESC
        </script>
        """)
    Page<KnowledgeArticleVO> selectCurrentPage(Page<KnowledgeArticleVO> page,
            @Param("keyword") String keyword, @Param("enabled") Boolean enabled);

    @Select(SUMMARY + ", v.manifestations, v.assessment_guide, v.applicability, v.review_evidence "
            + JOIN_CURRENT + " WHERE a.id=#{id}")
    KnowledgeArticleVO selectCurrent(@Param("id") Long id);

    @Select("<script>" + PUBLIC_SUMMARY + PUBLIC_JOIN + """
        <if test="keyword != null">
          AND (v.title LIKE #{keyword} OR v.category LIKE #{keyword} OR v.manifestations LIKE #{keyword}
            OR v.assessment_guide LIKE #{keyword} OR v.applicability LIKE #{keyword}
            OR v.source_name LIKE #{keyword})
        </if>
        ORDER BY a.updated_at DESC, a.id DESC
        LIMIT #{limit}
        </script>
        """)
    List<KnowledgeEntryVO> selectPublic(@Param("keyword") String keyword, @Param("limit") int limit);

    @Select("SELECT * FROM knowledge_article WHERE id=#{id} FOR UPDATE")
    KnowledgeArticle selectForUpdate(@Param("id") Long id);

    @Update("""
        UPDATE knowledge_article SET current_version=#{currentVersion}, enabled=#{enabled},
          revision=revision+1, updated_at=CURRENT_TIMESTAMP
        WHERE id=#{id} AND revision=#{revision}
        """)
    int change(KnowledgeArticle article);
}
