package com.fitness.service;

import com.fitness.mapper.AiStatMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-09 AI 数据看板：口径与 ai_qa_log 对齐，全部走聚合 SQL。
 */
@Service
@RequiredArgsConstructor
public class AiStatService {

    private final AiStatMapper statMapper;

    public Map<String, Object> dashboard(int days) {
        long total = statMapper.totalQa();
        long today = statMapper.todayQa();
        long direct = statMapper.directHit();
        long rejected = statMapper.rejected();
        long pendingFeedback = statMapper.pendingFeedback();
        long pendingUnknown = statMapper.pendingUnknown();
        long pendingHandoff = statMapper.pendingHandoff();
        long safety = statMapper.safetyBlocked();

        Map<String, Object> fb = statMapper.feedbackStat();
        long useful = toLong(fb == null ? null : fb.get("useful"));
        long useless = toLong(fb == null ? null : fb.get("useless"));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalQa", total);
        data.put("todayQa", today);
        data.put("hitRate", rate(direct, total));
        data.put("rejectRate", rate(rejected, total));
        data.put("avgLatencyMs", statMapper.avgLatency() == null ? 0 : Math.round(statMapper.avgLatency()));
        data.put("satisfaction", rate(useful, useful + useless));
        data.put("useful", useful);
        data.put("useless", useless);
        data.put("pendingFeedback", pendingFeedback);
        data.put("pendingUnknown", pendingUnknown);
        data.put("pendingHandoff", pendingHandoff);
        data.put("safetyBlocked", safety);

        Map<String, Object> knowledge = new LinkedHashMap<>();
        knowledge.put("qaPublished", statMapper.publishedQa());
        knowledge.put("qaTotal", statMapper.totalQaKnowledge());
        knowledge.put("activeChunks", statMapper.activeChunks());
        knowledge.put("publishedDocs", statMapper.publishedDocs());
        data.put("knowledge", knowledge);

        data.put("typeDistribution", normalizeTypes(statMapper.typeDistribution()));
        data.put("trend", statMapper.trend(days <= 0 ? 7 : days));
        data.put("topUnknown", statMapper.topUnknown());
        return data;
    }

    private List<Map<String, Object>> normalizeTypes(List<Map<String, Object>> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            int t = (int) toLong(r.get("type"));
            m.put("type", t);
            m.put("label", switch (t) {
                case 1 -> "知识命中";
                case 2 -> "RAG 生成";
                case 3 -> "无据兜底";
                case 4 -> "拒答";
                case 5 -> "安全拦截";
                default -> "其他";
            });
            m.put("count", toLong(r.get("cnt")));
            out.add(m);
        }
        return out;
    }

    private double rate(long numerator, long denominator) {
        if (denominator <= 0) return 0d;
        return BigDecimal.valueOf(numerator * 100d / denominator)
                .setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return 0L;
        }
    }
}
