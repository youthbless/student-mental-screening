package com.sms.service.student;

import com.sms.vo.KnowledgeEntryVO;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 小型审核知识库的本地检索。只负责排序，不判断医学相关性。
 */
@Component
public class KnowledgeRetriever {

    private static final int MIN_TERM_LENGTH = 2;
    private static final int MAX_TERM_LENGTH = 4;
    private static final int MIN_SCORE = 4;
    private static final int MAX_QUESTION_LENGTH = 120;

    public List<KnowledgeEntryVO> retrieve(String question, List<KnowledgeEntryVO> entries, int limit) {
        if (entries == null || entries.isEmpty() || limit < 1) {
            return List.of();
        }
        String normalized = normalize(question);
        if (normalized.length() < MIN_TERM_LENGTH) {
            return List.of();
        }
        if (normalized.length() > MAX_QUESTION_LENGTH) {
            normalized = normalized.substring(0, MAX_QUESTION_LENGTH);
        }
        Set<String> terms = terms(normalized);
        return entries.stream()
                .map(entry -> new Scored(entry, score(terms, normalize(searchableText(entry)))))
                .filter(scored -> scored.score() >= MIN_SCORE)
                .sorted(Comparator.comparingInt(Scored::score).reversed()
                        .thenComparing(scored -> scored.entry().getArticleId(),
                                Comparator.nullsLast(Long::compareTo)))
                .limit(limit)
                .map(Scored::entry)
                .collect(Collectors.toList());
    }

    private int score(Set<String> terms, String text) {
        int score = 0;
        for (String term : terms) {
            if (text.contains(term)) {
                score += term.length() * term.length();
            }
        }
        return score;
    }

    private Set<String> terms(String text) {
        Set<String> terms = new LinkedHashSet<>();
        for (int length = MIN_TERM_LENGTH; length <= MAX_TERM_LENGTH; length++) {
            for (int start = 0; start + length <= text.length(); start++) {
                terms.add(text.substring(start, start + length));
            }
        }
        return terms;
    }

    private String searchableText(KnowledgeEntryVO entry) {
        return String.join(" ",
                nullSafe(entry.getTitle()),
                nullSafe(entry.getCategory()),
                nullSafe(entry.getManifestations()),
                nullSafe(entry.getAssessmentGuide()),
                nullSafe(entry.getApplicability()));
    }

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{Z}\\s]+", "");
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private record Scored(KnowledgeEntryVO entry, int score) {
    }
}
