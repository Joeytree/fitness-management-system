package com.fitness.agent.knowledge;

import com.fitness.entity.KnowledgeDoc;
import com.fitness.entity.KnowledgeQa;
import com.fitness.mapper.KnowledgeChunkMapper;
import com.fitness.mapper.KnowledgeDocMapper;
import com.fitness.mapper.KnowledgeQaMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识检索：ngram 全文检索为主，短词走 LIKE 兜底，按得分过滤 + 去重。
 * 这是 F-03 的核心，供批 2 的问答接口与后台调试共用。
 */
@Service
@RequiredArgsConstructor
public class KnowledgeRetriever {

    /** 默认参数，后续由 ai_config 表覆盖（批 2） */
    public static final int DEFAULT_TOP_K = 3;
    public static final double DEFAULT_MIN_SCORE = 0.45;

    private final KnowledgeChunkMapper chunkMapper;
    private final KnowledgeQaMapper qaMapper;
    private final KnowledgeDocMapper docMapper;

    public record Result(List<ChunkHit> hits, double topConfidence, boolean hasEvidence) {
    }

    public Result retrieve(String query, Integer topK, Double minScore) {
        int k = topK == null || topK <= 0 ? DEFAULT_TOP_K : Math.min(topK, 10);
        double min = minScore == null ? DEFAULT_MIN_SCORE : minScore;
        String q = normalize(query);
        if (q.isEmpty()) return new Result(List.of(), 0d, false);

        List<ChunkHit> hits = chunkMapper.searchFulltext(q, k * 2);
        if (hits.isEmpty() && q.length() >= 2) {
            hits = chunkMapper.searchLike(q, k);
        }
        if (hits.isEmpty()) return new Result(List.of(), 0d, false);

        // 同一来源只保留最高分，避免一条 FAQ 多片占满名额
        Map<String, ChunkHit> best = new LinkedHashMap<>();
        for (ChunkHit h : hits) {
            String key = h.getSourceType() + ":" + h.getSourceId();
            ChunkHit prev = best.get(key);
            if (prev == null || safe(h.getScore()) > safe(prev.getScore())) best.put(key, h);
        }
        List<ChunkHit> ranked = new ArrayList<>(best.values());

        // 综合置信度：精确命中 = 1.0；
        // 有关键词命中 → 信任全文分（避免把「增肌…顺便减脂」这类口语问句压掉）；
        // 无关键词命中 → 大幅降权（压掉「租房合同要注意什么」命中器械条目这类跨域误召回）。
        for (ChunkHit h : ranked) {
            double tc = titleCoverage(q, h.getTitle());
            if (tc >= 0.6d) h.setExactMatch(true);
            double kw = keywordCoverage(q, h.getKeywords());
            double adj;
            if (h.isExactMatch()) adj = 1d;
            else if (kw > 0) adj = Math.max(kw, h.confidence());
            else adj = Math.max(tc, h.confidence() * 0.35);
            h.setAdjusted(round(adj));
        }
        ranked.sort((a, b) -> {
            int c = Double.compare(safe(b.getAdjusted()), safe(a.getAdjusted()));
            return c != 0 ? c : Double.compare(safe(b.getScore()), safe(a.getScore()));
        });

        List<ChunkHit> kept = ranked.stream()
                .filter(h -> h.isExactMatch() || safe(h.getAdjusted()) >= min)
                .limit(k)
                .toList();
        double top = kept.isEmpty() ? 0d : kept.get(0).adjustedConfidence();
        return new Result(kept, round(top), !kept.isEmpty());
    }

    /** 关键词覆盖率：查询命中的有效关键词数 ÷ min(有效关键词数, 4)，跳过「注意/什么」等通用词 */
    static double keywordCoverage(String query, String keywords) {
        if (query == null || keywords == null || keywords.isBlank()) return 0d;
        int total = 0, hit = 0;
        for (String raw : keywords.split("[,，]")) {
            String kw = raw.trim();
            if (kw.isEmpty() || STOP_WORDS.contains(kw)) continue;
            if (total >= 8) break;
            total++;
            if (query.contains(kw)) hit++;
        }
        if (total == 0) return 0d;
        return Math.min(1d, (double) hit / Math.min(total, 4));
    }

    /** 通用词不作为领域信号，否则「租房合同要注意什么」会被「使用器械前要注意什么」误召回 */
    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of(
            "什么", "怎么", "如何", "可以", "需要", "注意", "多久", "多少",
            "哪个", "还是", "是否", "能不能", "吗", "呢", "有", "和");

    /** 命中切片的可读答案：FAQ 取答案原文，文档取去标题后的正文 */
    public String answerText(ChunkHit hit) {
        if (hit.getSourceType() != null && hit.getSourceType() == 1) {
            KnowledgeQa qa = qaMapper.selectById(hit.getSourceId());
            if (qa != null && qa.getAnswer() != null && !qa.getAnswer().isBlank()) return qa.getAnswer();
        }
        String content = hit.getContent() == null ? "" : hit.getContent();
        String title = hit.getTitle() == null ? "" : hit.getTitle();
        if (!title.isEmpty() && content.startsWith(title + "\n")) {
            return content.substring(title.length() + 1).trim();
        }
        return content.trim();
    }

    /** 引用来源：FAQ 优先后台填写的 source，文档取标题 */
    public String sourceText(ChunkHit hit) {
        if (hit.getSourceType() != null && hit.getSourceType() == 1) {
            KnowledgeQa qa = qaMapper.selectById(hit.getSourceId());
            if (qa != null) {
                if (qa.getSource() != null && !qa.getSource().isBlank()) return qa.getSource();
                return qa.getQuestion();
            }
        }
        if (hit.getSourceType() != null && hit.getSourceType() == 2) {
            KnowledgeDoc doc = docMapper.selectById(hit.getSourceId());
            if (doc != null && doc.getTitle() != null) return doc.getTitle();
        }
        return hit.getTitle();
    }

    /** 去掉多余空白与常见语气词，提升 ngram 命中率 */
    static String normalize(String q) {
        if (q == null) return "";
        String s = q.trim().replaceAll("\\s+", " ");
        s = s.replaceAll("^(请问|想问下|我想问一下|我想知道)", "");
        s = s.replaceAll("[?？!！。]+$", "");
        return s.trim();
    }

    /** 标题覆盖率：按 2-gram 计算，避免「长问句总能凑满全文得分」造成的误判 */
    static double titleCoverage(String query, String title) {
        java.util.Set<String> qs = bigrams(query);
        if (qs.isEmpty()) return 0d;
        java.util.Set<String> ts = bigrams(title);
        long hit = qs.stream().filter(ts::contains).count();
        return (double) hit / qs.size();
    }

    private static java.util.Set<String> bigrams(String text) {
        java.util.Set<String> set = new java.util.LinkedHashSet<>();
        if (text == null) return set;
        String t = text.replaceAll("[\\s\\p{Punct}，。？！、；：“”‘’（）《》…—]", "");
        for (int i = 0; i + 1 < t.length(); i++) {
            String g = t.substring(i, i + 2);
            // 剔除含通用虚词的 2-gram，否则「注意/什么」会让「租房合同要注意什么」误配器械条目
            if (STOP_CHARS.indexOf(g.charAt(0)) >= 0 || STOP_CHARS.indexOf(g.charAt(1)) >= 0) continue;
            set.add(g);
        }
        if (t.length() == 1 && STOP_CHARS.indexOf(t.charAt(0)) < 0) set.add(t);
        return set;
    }

    /** 通用虚词单字：命中含这些字的 2-gram 不作为领域相似信号 */
    private static final String STOP_CHARS = "的了呢吗什么怎如何可以需要注意多少还是和要会这那我你他";

    private static double safe(Double v) {
        return v == null ? 0d : v;
    }

    private static double round(double v) {
        return Math.round(v * 1000d) / 1000d;
    }
}
