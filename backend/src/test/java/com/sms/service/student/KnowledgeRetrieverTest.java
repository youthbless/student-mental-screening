package com.sms.service.student;

import com.sms.vo.KnowledgeEntryVO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnowledgeRetrieverTest {

    private final KnowledgeRetriever retriever = new KnowledgeRetriever();

    @Test
    void retrievesChineseQuestionByTitleAndCategoryTerms() {
        KnowledgeEntryVO anxiety = entry(1L, "焦虑与普通紧张的区别", "焦虑",
                "反复担心、紧张不安", "专业评估会了解持续时间、生活影响和功能变化", "适用于高校学生了解一般知识");

        List<KnowledgeEntryVO> result = retriever.retrieve("焦虑和普通紧张有什么区别", List.of(anxiety), 3);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getArticleId());
    }

    @Test
    void unrelatedOrTooShortQuestionReturnsNoEntry() {
        KnowledgeEntryVO anxiety = entry(1L, "焦虑与普通紧张的区别", "焦虑",
                "反复担心、紧张不安", "专业评估会了解持续时间、生活影响和功能变化", "适用于高校学生了解一般知识");

        assertTrue(retriever.retrieve("校园卡怎么办理", List.of(anxiety), 3).isEmpty());
        assertTrue(retriever.retrieve("你好", List.of(anxiety), 3).isEmpty());
        assertTrue(retriever.retrieve("焦", List.of(anxiety), 3).isEmpty());
    }

    @Test
    void ordersRelevantEntriesByScoreAndRespectsLimit() {
        KnowledgeEntryVO anxiety = entry(1L, "焦虑与普通紧张的区别", "焦虑",
                "反复担心、紧张不安", "专业评估会了解持续时间、生活影响和功能变化", "适用于高校学生了解一般知识");
        KnowledgeEntryVO brief = entry(2L, "焦虑", "焦虑", "担心", "一般评估说明", "一般知识");
        KnowledgeEntryVO depression = entry(3L, "抑郁的常见表现", "抑郁", "情绪低落", "专业评估", "一般知识");

        List<KnowledgeEntryVO> topOne = retriever.retrieve("焦虑和普通紧张有什么区别",
                List.of(depression, brief, anxiety), 1);
        List<KnowledgeEntryVO> topTwo = retriever.retrieve("焦虑和普通紧张有什么区别",
                List.of(depression, brief, anxiety), 2);

        assertEquals(List.of(1L), topOne.stream().map(KnowledgeEntryVO::getArticleId).toList());
        assertEquals(List.of(1L, 2L), topTwo.stream().map(KnowledgeEntryVO::getArticleId).toList());
    }

    private KnowledgeEntryVO entry(Long id, String title, String category, String manifestations,
                                   String guide, String applicability) {
        KnowledgeEntryVO entry = new KnowledgeEntryVO();
        entry.setArticleId(id);
        entry.setVersion(1);
        entry.setTitle(title);
        entry.setCategory(category);
        entry.setManifestations(manifestations);
        entry.setAssessmentGuide(guide);
        entry.setApplicability(applicability);
        entry.setSourceName("虚构来源");
        entry.setSourceUrl("https://example.org/source");
        entry.setReviewerName("虚构审核人");
        return entry;
    }
}
