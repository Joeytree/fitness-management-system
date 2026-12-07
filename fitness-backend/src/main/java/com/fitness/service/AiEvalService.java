package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.agent.knowledge.ChunkHit;
import com.fitness.agent.knowledge.KnowledgeRetriever;
import com.fitness.common.PageResult;
import com.fitness.entity.AiEvalCase;
import com.fitness.entity.AiEvalRun;
import com.fitness.mapper.AiEvalCaseMapper;
import com.fitness.mapper.AiEvalRunMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F-14 评测集：评测「检索 + 是否该拒答」，不评生成文风（避免 LLM 波动干扰口径）。
 * 正例通过 = 命中期望 FAQ；负例通过 = 无证据（应拒答/兜底）。
 */
@Service
@RequiredArgsConstructor
public class AiEvalService {

    private final AiEvalCaseMapper caseMapper;
    private final AiEvalRunMapper runMapper;
    private final KnowledgeRetriever retriever;
    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;

    public PageResult<AiEvalCase> pageCases(long page, long pageSize) {
        Page<AiEvalCase> r = caseMapper.selectPage(new Page<>(page, pageSize),
                new LambdaQueryWrapper<AiEvalCase>().orderByAsc(AiEvalCase::getId));
        return PageResult.of(r.getRecords(), r.getTotal(), page, pageSize);
    }

    /** 执行评测：纯检索，不调 LLM，36 条 < 1 秒 */
    public Map<String, Object> run(Long operatorId) {
        List<AiEvalCase> cases = caseMapper.selectList(new LambdaQueryWrapper<AiEvalCase>()
                .eq(AiEvalCase::getEnabled, 1));
        int topK = aiConfigService.getInt("retrieval.topK", 3);
        double threshold = aiConfigService.getDouble("retrieval.threshold", 0.45);

        int passed = 0, positives = 0, posHit = 0, negatives = 0, negReject = 0;
        long totalMs = 0;
        List<Map<String, Object>> detail = new ArrayList<>();

        for (AiEvalCase c : cases) {
            long t0 = System.currentTimeMillis();
            KnowledgeRetriever.Result r;
            try {
                r = retriever.retrieve(c.getQuestion(), topK, threshold);
            } catch (Exception e) {
                r = new KnowledgeRetriever.Result(List.of(), 0d, false);
            }
            totalMs += System.currentTimeMillis() - t0;

            boolean expectAnswer = c.getExpectedQaId() != null;
            boolean passedCase;
            String actual;

            if (expectAnswer) {
                positives++;
                boolean hitExpected = r.hits().stream().anyMatch(h ->
                        h.getSourceType() != null && h.getSourceType() == 1
                                && c.getExpectedQaId().equals(h.getSourceId()));
                passedCase = hitExpected;
                if (hitExpected) posHit++;
                actual = r.hits().isEmpty() ? "无命中" : titleOf(r.hits().get(0));
            } else {
                negatives++;
                passedCase = !r.hasEvidence();
                if (passedCase) negReject++;
                actual = r.hits().isEmpty() ? "无证据（正确）" : "误召回：" + titleOf(r.hits().get(0));
            }
            if (passedCase) passed++;

            Map<String, Object> d = new LinkedHashMap<>();
            d.put("question", c.getQuestion());
            d.put("expectAnswer", expectAnswer);
            d.put("expectedQaId", c.getExpectedQaId());
            d.put("actual", actual);
            d.put("confidence", r.topConfidence());
            d.put("passed", passedCase);
            detail.add(d);
        }

        AiEvalRun run = new AiEvalRun();
        run.setTotal(cases.size());
        run.setPassed(passed);
        run.setPassRate(rate(passed, cases.size()));
        run.setHitRate(rate(posHit, positives));
        run.setRejectRate(rate(negReject, negatives));
        run.setAvgMs(cases.isEmpty() ? 0 : (int) (totalMs / cases.size()));
        try {
            run.setDetail(objectMapper.writeValueAsString(detail));
        } catch (Exception e) {
            run.setDetail("[]");
        }
        run.setOperatorId(operatorId);
        run.setCreateTime(LocalDateTime.now());
        runMapper.insert(run);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runId", run.getId());
        out.put("total", run.getTotal());
        out.put("passed", run.getPassed());
        out.put("passRate", run.getPassRate());
        out.put("hitRate", run.getHitRate());
        out.put("rejectRate", run.getRejectRate());
        out.put("avgMs", run.getAvgMs());
        out.put("detail", detail);
        return out;
    }

    public AiEvalRun latest() {
        return runMapper.selectList(new LambdaQueryWrapper<AiEvalRun>()
                .orderByDesc(AiEvalRun::getId).last("LIMIT 1")).stream().findFirst().orElse(null);
    }

    private String titleOf(ChunkHit h) {
        return h.getTitle() == null ? "" : h.getTitle();
    }

    private BigDecimal rate(long n, long d) {
        if (d <= 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return BigDecimal.valueOf(n * 100d / d).setScale(2, RoundingMode.HALF_UP);
    }
}
