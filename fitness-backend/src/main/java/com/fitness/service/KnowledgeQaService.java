package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.agent.knowledge.ChunkHit;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.dto.KnowledgeQaRequest;
import com.fitness.entity.AiQaVersion;
import com.fitness.entity.KnowledgeChunk;
import com.fitness.entity.KnowledgeQa;
import com.fitness.mapper.AiQaVersionMapper;
import com.fitness.mapper.KnowledgeChunkMapper;
import com.fitness.mapper.KnowledgeQaMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识条目（FAQ）管理：CRUD + 版本快照 + 上下架，并同步维护检索切片。
 */
@Service
@RequiredArgsConstructor
public class KnowledgeQaService {

    private final KnowledgeQaMapper qaMapper;
    private final KnowledgeChunkMapper chunkMapper;
    private final AiQaVersionMapper versionMapper;
    private final ObjectMapper objectMapper;

    public PageResult<KnowledgeQa> page(String keyword, String category, Integer status,
                                        long page, long pageSize) {
        LambdaQueryWrapper<KnowledgeQa> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            w.and(q -> q.like(KnowledgeQa::getQuestion, keyword)
                    .or().like(KnowledgeQa::getAnswer, keyword)
                    .or().like(KnowledgeQa::getKeywords, keyword));
        }
        if (StringUtils.hasText(category)) w.eq(KnowledgeQa::getCategory, category);
        if (status != null) w.eq(KnowledgeQa::getStatus, status);
        w.orderByDesc(KnowledgeQa::getId);
        Page<KnowledgeQa> result = qaMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    public KnowledgeQa detail(Long id) {
        KnowledgeQa qa = qaMapper.selectById(id);
        if (qa == null) throw new BusinessException(ResultCode.NOT_FOUND, "知识条目不存在");
        return qa;
    }

    @Transactional
    public Long create(KnowledgeQaRequest req, Long editorId) {
        validate(req);
        KnowledgeQa qa = new KnowledgeQa();
        apply(qa, req);
        qa.setStatus(req.getStatus() == null ? 0 : req.getStatus());
        qa.setVersion(1);
        qa.setHitCount(0);
        qa.setHelpfulCount(0);
        qa.setUnhelpfulCount(0);
        qa.setCreateBy(editorId);
        qaMapper.insert(qa);
        snapshot(qa, editorId);
        syncChunk(qa);
        return qa.getId();
    }

    @Transactional
    public void update(Long id, KnowledgeQaRequest req, Long editorId) {
        validate(req);
        KnowledgeQa qa = detail(id);
        apply(qa, req);
        qa.setVersion(qa.getVersion() == null ? 2 : qa.getVersion() + 1);
        qaMapper.updateById(qa);
        snapshot(qa, editorId);
        syncChunk(qa);
    }

    /** 上架/下架（1 发布，0 下架），同步切片状态 */
    @Transactional
    public void changeStatus(Long id, Integer status) {
        KnowledgeQa qa = detail(id);
        qa.setStatus(status);
        qaMapper.updateById(qa);
        syncChunk(qa);
    }

    @Transactional
    public void delete(Long id) {
        detail(id);
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getSourceType, 1).eq(KnowledgeChunk::getSourceId, id));
        versionMapper.delete(new LambdaQueryWrapper<AiQaVersion>().eq(AiQaVersion::getQaId, id));
        qaMapper.deleteById(id);
    }

    public List<AiQaVersion> versions(Long id) {
        detail(id);
        return versionMapper.selectList(new LambdaQueryWrapper<AiQaVersion>()
                .eq(AiQaVersion::getQaId, id).orderByDesc(AiQaVersion::getVersion));
    }

    /** 回滚到指定版本（生成新版本，不覆盖历史） */
    @Transactional
    public void rollback(Long id, Integer version, Long editorId) {
        detail(id);
        AiQaVersion target = versionMapper.selectOne(new LambdaQueryWrapper<AiQaVersion>()
                .eq(AiQaVersion::getQaId, id).eq(AiQaVersion::getVersion, version));
        if (target == null) throw new BusinessException(ResultCode.NOT_FOUND, "该版本不存在");
        try {
            Map<String, Object> snap = objectMapper.readValue(target.getSnapshot(), Map.class);
            KnowledgeQa qa = detail(id);
            qa.setQuestion(str(snap.get("question")));
            qa.setAnswer(str(snap.get("answer")));
            qa.setKeywords(str(snap.get("keywords")));
            qa.setSynonyms(str(snap.get("synonyms")));
            qa.setSource(str(snap.get("source")));
            qa.setCategory(str(snap.get("category")));
            qa.setVersion(qa.getVersion() == null ? 1 : qa.getVersion() + 1);
            qaMapper.updateById(qa);
            snapshot(qa, editorId);
            syncChunk(qa);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "版本回滚失败：" + e.getMessage());
        }
    }

    /** 分类统计 */
    public List<Map<String, Object>> categories() {
        List<KnowledgeQa> all = qaMapper.selectList(new LambdaQueryWrapper<KnowledgeQa>()
                .select(KnowledgeQa::getCategory, KnowledgeQa::getStatus));
        Map<String, long[]> agg = new LinkedHashMap<>();
        for (KnowledgeQa qa : all) {
            String c = StringUtils.hasText(qa.getCategory()) ? qa.getCategory() : "未分类";
            long[] v = agg.computeIfAbsent(c, k -> new long[2]);
            v[0]++;
            if (qa.getStatus() != null && qa.getStatus() == 1) v[1]++;
        }
        return agg.entrySet().stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("category", e.getKey());
            m.put("total", e.getValue()[0]);
            m.put("published", e.getValue()[1]);
            return m;
        }).toList();
    }

    // ---------------------------------------------------------------- F-10 生命周期
    /** 过期/临期/无到期日统计 */
    public Map<String, Object> lifecycleStats(int days) {
        java.time.LocalDate today = java.time.LocalDate.now();
        java.time.LocalDate deadline = today.plusDays(days <= 0 ? 7 : days);
        long overdue = qaMapper.selectCount(new LambdaQueryWrapper<KnowledgeQa>()
                .lt(KnowledgeQa::getReviewDue, today)
                .eq(KnowledgeQa::getStatus, 1));
        long dueSoon = qaMapper.selectCount(new LambdaQueryWrapper<KnowledgeQa>()
                .ge(KnowledgeQa::getReviewDue, today)
                .le(KnowledgeQa::getReviewDue, deadline)
                .eq(KnowledgeQa::getStatus, 1));
        long noDue = qaMapper.selectCount(new LambdaQueryWrapper<KnowledgeQa>()
                .isNull(KnowledgeQa::getReviewDue));
        long published = qaMapper.selectCount(new LambdaQueryWrapper<KnowledgeQa>()
                .eq(KnowledgeQa::getStatus, 1));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("overdue", overdue);
        m.put("dueSoon", dueSoon);
        m.put("noDue", noDue);
        m.put("published", published);
        m.put("windowDays", days <= 0 ? 7 : days);
        return m;
    }

    /** 临期/过期清单：review_due <= today+days，按到期日升序 */
    public PageResult<KnowledgeQa> expiring(int days, long page, long pageSize) {
        java.time.LocalDate deadline = java.time.LocalDate.now().plusDays(days <= 0 ? 7 : days);
        Page<KnowledgeQa> result = qaMapper.selectPage(new Page<>(page, pageSize),
                new LambdaQueryWrapper<KnowledgeQa>()
                        .isNotNull(KnowledgeQa::getReviewDue)
                        .le(KnowledgeQa::getReviewDue, deadline)
                        .eq(KnowledgeQa::getStatus, 1)
                        .orderByAsc(KnowledgeQa::getReviewDue));
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    /** 设置/清除到期日 */
    public void setReviewDue(Long id, java.time.LocalDate due) {
        KnowledgeQa qa = detail(id);
        qa.setReviewDue(due);
        qaMapper.updateById(qa);
    }

    /** 批量延期：无到期日按今天算，再加 N 天 */
    public int postpone(List<Long> ids, int days) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择条目");
        }
        if (ids.size() > 200) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单次最多 200 条");
        }
        int step = days <= 0 ? 90 : days;
        java.time.LocalDate today = java.time.LocalDate.now();
        int ok = 0;
        for (Long id : ids) {
            KnowledgeQa qa = qaMapper.selectById(id);
            if (qa == null) continue;
            java.time.LocalDate base = qa.getReviewDue() == null || qa.getReviewDue().isBefore(today)
                    ? today : qa.getReviewDue();
            qa.setReviewDue(base.plusDays(step));
            qaMapper.updateById(qa);
            ok++;
        }
        return ok;
    }

    // ---------------------------------------------------------------- 内部
    private void validate(KnowledgeQaRequest req) {
        if (!StringUtils.hasText(req.getQuestion())) throw new BusinessException(ResultCode.BAD_REQUEST, "问题不能为空");
        if (!StringUtils.hasText(req.getAnswer())) throw new BusinessException(ResultCode.BAD_REQUEST, "答案不能为空");
        if (!StringUtils.hasText(req.getCategory())) req.setCategory("未分类");
    }

    private void apply(KnowledgeQa qa, KnowledgeQaRequest req) {
        qa.setCategory(req.getCategory());
        qa.setQuestion(req.getQuestion().trim());
        qa.setAnswer(req.getAnswer().trim());
        qa.setKeywords(req.getKeywords());
        qa.setSynonyms(req.getSynonyms());
        qa.setTags(req.getTags());
        qa.setSource(req.getSource());
        qa.setOwnerId(req.getOwnerId());
        qa.setReviewDue(req.getReviewDue());
    }

    private void snapshot(KnowledgeQa qa, Long editorId) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("question", qa.getQuestion());
        snap.put("answer", qa.getAnswer());
        snap.put("keywords", qa.getKeywords());
        snap.put("synonyms", qa.getSynonyms());
        snap.put("source", qa.getSource());
        snap.put("category", qa.getCategory());
        AiQaVersion v = new AiQaVersion();
        v.setQaId(qa.getId());
        v.setVersion(qa.getVersion() == null ? 1 : qa.getVersion());
        try {
            v.setSnapshot(objectMapper.writeValueAsString(snap));
        } catch (Exception e) {
            v.setSnapshot("{}");
        }
        v.setEditorId(editorId);
        v.setCreateTime(LocalDateTime.now());
        try {
            versionMapper.insert(v);
        } catch (Exception ignored) {
            // 同版本重复快照（并发）忽略
        }
    }

    /** 上架才可检索；内容 = 问题 + 答案，关键词与同义词一并进索引 */
    private void syncChunk(KnowledgeQa qa) {
        KnowledgeChunk chunk = chunkMapper.selectOne(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getSourceType, 1)
                .eq(KnowledgeChunk::getSourceId, qa.getId())
                .eq(KnowledgeChunk::getChunkNo, 1));
        String content = qa.getQuestion() + "\n" + (qa.getAnswer() == null ? "" : qa.getAnswer());
        String keywords = joinKeywords(qa.getKeywords(), qa.getSynonyms());
        boolean active = qa.getStatus() != null && qa.getStatus() == 1;

        if (chunk == null) {
            chunk = new KnowledgeChunk();
            chunk.setSourceType(1);
            chunk.setSourceId(qa.getId());
            chunk.setChunkNo(1);
            chunk.setTitle(qa.getQuestion());
            chunk.setContent(content);
            chunk.setKeywords(keywords);
            chunk.setCharLen(content.length());
            chunk.setStatus(active ? 1 : 0);
            chunkMapper.insert(chunk);
        } else {
            chunk.setTitle(qa.getQuestion());
            chunk.setContent(content);
            chunk.setKeywords(keywords);
            chunk.setCharLen(content.length());
            chunk.setStatus(active ? 1 : 0);
            chunkMapper.updateById(chunk);
        }
    }

    private String joinKeywords(String keywords, String synonyms) {
        StringBuilder sb = new StringBuilder();
        if (StringUtils.hasText(keywords)) sb.append(keywords.trim());
        if (StringUtils.hasText(synonyms)) {
            if (sb.length() > 0) sb.append(',');
            sb.append(synonyms.trim());
        }
        return sb.toString();
    }

    private String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
