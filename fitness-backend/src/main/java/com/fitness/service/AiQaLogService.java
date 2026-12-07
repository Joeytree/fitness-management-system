package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fitness.agent.knowledge.ChunkHit;
import com.fitness.common.PageResult;
import com.fitness.entity.AiQaLog;
import com.fitness.entity.AiSafetyLog;
import com.fitness.entity.AiUnknownQuestion;
import com.fitness.entity.KnowledgeChunk;
import com.fitness.mapper.AiQaLogMapper;
import com.fitness.mapper.AiSafetyLogMapper;
import com.fitness.mapper.AiUnknownQuestionMapper;
import com.fitness.mapper.KnowledgeChunkMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 问答日志 / 未命中池 / 安全拦截记录
 */
@Service
@RequiredArgsConstructor
public class AiQaLogService {

    private final AiQaLogMapper logMapper;
    private final AiUnknownQuestionMapper unknownMapper;
    private final AiSafetyLogMapper safetyLogMapper;
    private final KnowledgeChunkMapper chunkMapper;

    @Transactional
    public Long record(Long userId, String sessionId, String question, String answer, int answerType,
                       String intent, List<ChunkHit> hits, double topScore, double confidence,
                       boolean cited, String model, long latencyMs) {
        AiQaLog log = new AiQaLog();
        log.setUserId(userId);
        log.setSessionId(sessionId);
        log.setQuestion(truncate(question, 1000));
        log.setAnswer(answer);
        log.setAnswerType(answerType);
        log.setIntent(intent);
        if (hits != null && !hits.isEmpty()) {
            log.setHitChunkIds(hits.stream().map(h -> String.valueOf(h.getId()))
                    .collect(Collectors.joining(",")));
            log.setHitQaIds(hits.stream().filter(h -> h.getSourceType() != null && h.getSourceType() == 1)
                    .map(h -> String.valueOf(h.getSourceId())).collect(Collectors.joining(",")));
        }
        log.setTopScore(BigDecimal.valueOf(topScore));
        log.setConfidence(BigDecimal.valueOf(confidence));
        log.setCited(cited ? 1 : 0);
        log.setModel(model);
        log.setPromptVersion("v1");
        log.setLatencyMs((int) Math.min(latencyMs, Integer.MAX_VALUE));
        log.setFeedback(0);
        log.setHandoff(0);
        logMapper.insert(log);
        return log.getId();
    }

    /** 未命中入池：按归一化问法去重，命中则累加次数 */
    @Transactional
    public void recordUnknown(String question, Long logId) {
        String norm = normalize(question);
        if (norm.isEmpty()) return;
        AiUnknownQuestion exist = unknownMapper.selectOne(new LambdaQueryWrapper<AiUnknownQuestion>()
                .eq(AiUnknownQuestion::getNormalized, norm).last("LIMIT 1"));
        if (exist != null) {
            exist.setAskCount((exist.getAskCount() == null ? 0 : exist.getAskCount()) + 1);
            exist.setLastLogId(logId);
            exist.setLastTime(LocalDateTime.now());
            unknownMapper.updateById(exist);
            return;
        }
        AiUnknownQuestion u = new AiUnknownQuestion();
        u.setQuestion(truncate(question, 500));
        u.setNormalized(norm);
        u.setAskCount(1);
        u.setLastLogId(logId);
        u.setStatus(0);
        u.setFirstTime(LocalDateTime.now());
        u.setLastTime(LocalDateTime.now());
        unknownMapper.insert(u);
    }

    @Transactional
    public void recordSafety(Long userId, String question, String hitWord, int layer) {
        AiSafetyLog s = new AiSafetyLog();
        s.setUserId(userId);
        s.setQuestion(truncate(question, 1000));
        s.setHitWord(hitWord);
        s.setLayer(layer);
        s.setBlocked(1);
        s.setAppeal(0);
        s.setReviewStatus(0);
        s.setCreateTime(LocalDateTime.now());
        safetyLogMapper.insert(s);
    }

    public PageResult<AiQaLog> page(Long userId, Integer answerType, long page, long pageSize) {
        LambdaQueryWrapper<AiQaLog> w = new LambdaQueryWrapper<AiQaLog>()
                .select(AiQaLog::getId, AiQaLog::getUserId, AiQaLog::getSessionId, AiQaLog::getQuestion,
                        AiQaLog::getAnswerType, AiQaLog::getIntent, AiQaLog::getConfidence, AiQaLog::getCited,
                        AiQaLog::getLatencyMs, AiQaLog::getModel, AiQaLog::getFeedback, AiQaLog::getCreateTime)
                .orderByDesc(AiQaLog::getId);
        if (userId != null) w.eq(AiQaLog::getUserId, userId);
        if (answerType != null) w.eq(AiQaLog::getAnswerType, answerType);
        Page<AiQaLog> result = logMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    /** 引用详情：日志 + 命中切片原文 */
    public Map<String, Object> detail(Long id) {
        AiQaLog log = logMapper.selectById(id);
        if (log == null) throw new com.fitness.common.BusinessException(
                com.fitness.common.ResultCode.NOT_FOUND, "问答记录不存在");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("log", log);
        List<Map<String, Object>> refs = new ArrayList<>();
        if (log.getHitChunkIds() != null && !log.getHitChunkIds().isBlank()) {
            List<Long> ids = new ArrayList<>();
            for (String s : log.getHitChunkIds().split(",")) {
                try { ids.add(Long.parseLong(s.trim())); } catch (Exception ignored) { }
            }
            if (!ids.isEmpty()) {
                for (KnowledgeChunk c : chunkMapper.selectBatchIds(ids)) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("chunkId", c.getId());
                    m.put("sourceType", c.getSourceType());
                    m.put("sourceId", c.getSourceId());
                    m.put("title", c.getTitle());
                    m.put("content", c.getContent());
                    refs.add(m);
                }
            }
        }
        data.put("references", refs);
        return data;
    }

    private String normalize(String q) {
        if (q == null) return "";
        return q.replaceAll("[\\s\\p{Punct}，。？！、；：“”‘’（）《》…—]", "").toLowerCase();
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
