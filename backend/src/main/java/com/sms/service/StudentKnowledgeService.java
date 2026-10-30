package com.sms.service;

import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.utils.SqlLike;
import com.sms.security.RateLimiter;
import com.sms.mapper.KnowledgeArticleMapper;
import com.sms.service.llm.FallbackTemplates;
import com.sms.service.llm.LlmService;
import com.sms.vo.KnowledgeAnswerVO;
import com.sms.vo.KnowledgeEntryVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class StudentKnowledgeService {

    private static final int MAX_ENTRIES_FOR_RETRIEVAL = 200;
    private static final int MAX_SOURCES = 3;
    private static final int MAX_SEARCH_KEYWORD_LENGTH = 80;
    private static final int MAX_SEARCH_LIMIT = 50;

    /** 明确危机表述走固定提示，不交由模型判断或生成。 */
    private static final List<String> CRISIS_TERMS = List.of(
            "自杀", "轻生", "想死", "不想活", "活不下去", "结束生命", "结束自己",
            "伤害自己", "自残", "割腕", "跳楼", "死了算了", "活着没意思", "去死",
            "suicide", "selfharm", "killmyself");

    private final KnowledgeArticleMapper articles;
    private final LlmService llmService;
    private final ConsentService consentService;
    private final KnowledgeRetriever retriever;

    public StudentKnowledgeService(KnowledgeArticleMapper articles, LlmService llmService,
                                   ConsentService consentService, KnowledgeRetriever retriever) {
        this.articles = articles;
        this.llmService = llmService;
        this.consentService = consentService;
        this.retriever = retriever;
    }

    public List<KnowledgeEntryVO> search(String keyword, int limit) {
        if (limit < 1 || limit > MAX_SEARCH_LIMIT) {
            throw new BizException(400, "知识条目数量须为 1–50 条");
        }
        String text = keyword == null ? null : keyword.trim();
        if (text != null && text.length() > MAX_SEARCH_KEYWORD_LENGTH) {
            throw new BizException(400, "搜索词最多 80 字");
        }
        // text 已 trim，此处沿用 isEmpty 判空：全角空格不算空白，会照常参与匹配。
        String pattern = text == null || text.isEmpty() ? null : "%" + SqlLike.escape(text) + "%";
        List<KnowledgeEntryVO> result = articles.selectPublic(pattern, limit);
        return result == null ? List.of() : result;
    }

    public KnowledgeAnswerVO ask(Long userId, String question) {
        consentService.requireAgreed(userId);
        String text = question.trim();
        if (isCrisis(text)) {
            return crisisAnswer();
        }
        if (!RateLimiter.tryAcquireKnowledge(userId)) {
            throw new BizException(ResultCode.RATE_LIMITED);
        }

        List<KnowledgeEntryVO> entries = articles.selectPublic(null, MAX_ENTRIES_FOR_RETRIEVAL);
        List<KnowledgeEntryVO> matched = retriever.retrieve(text, entries == null ? List.of() : entries, MAX_SOURCES);
        if (matched.isEmpty()) {
            return insufficientAnswer();
        }

        List<LlmService.KnowledgeMaterial> materials = matched.stream()
                .map(this::material)
                .toList();
        LlmService.KnowledgeReply reply = null;
        try {
            reply = llmService.knowledgeAnswer(text, materials);
        } catch (RuntimeException e) {
            log.warn("知识问答模型调用失败，回退到已审核资料原文");
        }

        if (!usable(reply, matched)) {
            return fallbackAnswer(matched, materials);
        }
        List<KnowledgeEntryVO> sources = citedSources(reply.citedArticleIds(), matched);
        if (sources.isEmpty()) {
            return fallbackAnswer(matched, materials);
        }
        return answer(reply.answer(), sources, false, false, reply.fallback());
    }

    private boolean usable(LlmService.KnowledgeReply reply, List<KnowledgeEntryVO> matched) {
        if (reply == null || reply.answer() == null || reply.answer().isBlank()
                || reply.citedArticleIds() == null || reply.citedArticleIds().isEmpty()) {
            return false;
        }
        Set<Long> allowed = new LinkedHashSet<>();
        for (KnowledgeEntryVO entry : matched) {
            allowed.add(entry.getArticleId());
        }
        for (Long id : reply.citedArticleIds()) {
            if (id == null || !allowed.contains(id)) {
                return false;
            }
        }
        return true;
    }

    private List<KnowledgeEntryVO> citedSources(List<Long> citedIds, List<KnowledgeEntryVO> matched) {
        Map<Long, KnowledgeEntryVO> byId = new LinkedHashMap<>();
        for (KnowledgeEntryVO entry : matched) {
            byId.put(entry.getArticleId(), entry);
        }
        List<KnowledgeEntryVO> sources = new ArrayList<>();
        for (Long id : new LinkedHashSet<>(citedIds)) {
            KnowledgeEntryVO entry = byId.get(id);
            if (entry != null) {
                sources.add(entry);
            }
        }
        return sources;
    }

    private KnowledgeAnswerVO fallbackAnswer(List<KnowledgeEntryVO> matched,
                                             List<LlmService.KnowledgeMaterial> materials) {
        LlmService.KnowledgeReply fallback = FallbackTemplates.knowledgeFallback(materials);
        return answer(fallback.answer(), matched, false, false, true);
    }

    private KnowledgeAnswerVO crisisAnswer() {
        return answer("你刚才的描述可能涉及人身安全风险。请先确保自己处于安全环境，立即联系身边可信任的人、"
                        + "辅导员或学校心理中心；如果存在立即危险，请拨打 110 或 120，或前往就近急诊。"
                        + "全国心理援助热线：12356。这是固定安全提示，不是 AI 诊断，也不能替代紧急救助。",
                List.of(), true, false, false);
    }

    private KnowledgeAnswerVO insufficientAnswer() {
        return answer("当前没有找到可引用的已审核知识资料。我不能在缺少可信来源时给出知识性回答。"
                        + "你可以换一种问法，或直接联系学校心理中心；如果情况紧急，请拨打 110 或 120。",
                List.of(), false, true, false);
    }

    private KnowledgeAnswerVO answer(String text, List<KnowledgeEntryVO> sources,
                                     boolean crisis, boolean insufficient, boolean degraded) {
        KnowledgeAnswerVO result = new KnowledgeAnswerVO();
        result.setAnswer(text);
        result.setSources(sources);
        result.setCrisis(crisis);
        result.setInsufficient(insufficient);
        result.setDegraded(degraded);
        return result;
    }

    private LlmService.KnowledgeMaterial material(KnowledgeEntryVO entry) {
        return new LlmService.KnowledgeMaterial(entry.getArticleId(), entry.getVersion(), entry.getTitle(),
                entry.getCategory(), entry.getManifestations(), entry.getAssessmentGuide(), entry.getApplicability());
    }

    private boolean isCrisis(String question) {
        String normalized = KnowledgeRetriever.normalize(question);
        for (String term : CRISIS_TERMS) {
            if (normalized.contains(term.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
