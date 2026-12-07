package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.entity.AiSafetyLog;
import com.fitness.entity.AiSafetyWord;
import com.fitness.mapper.AiSafetyLogMapper;
import com.fitness.mapper.AiSafetyWordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * F-11 安全词库：词条 CRUD + 命中词缓存 + 拦截记录复核。
 * 词库 30 秒缓存，后台改完最多半分钟生效，避免每句话查库。
 */
@Service
@RequiredArgsConstructor
public class AiSafetyService {

    private static final long TTL_MS = 30_000L;

    private final AiSafetyWordMapper wordMapper;
    private final AiSafetyLogMapper logMapper;

    private volatile List<AiSafetyWord> cache;
    private volatile long expireAt;

    public record Hit(AiSafetyWord word) {
    }

    /** 返回命中的词条（已考虑启用状态与白名单短语） */
    public AiSafetyWord match(String input) {
        if (input == null || input.isBlank()) return null;
        for (AiSafetyWord w : words()) {
            if (w.getWord() == null || w.getWord().isBlank()) continue;
            if (!input.contains(w.getWord())) continue;
            String white = w.getWhitelistPhrase();
            if (StringUtils.hasText(white) && input.contains(white)) continue;
            return w;
        }
        return null;
    }

    private List<AiSafetyWord> words() {
        long now = System.currentTimeMillis();
        if (cache != null && expireAt > now) return cache;
        List<AiSafetyWord> list = wordMapper.selectList(new LambdaQueryWrapper<AiSafetyWord>()
                .eq(AiSafetyWord::getEnabled, 1)
                .orderByDesc(AiSafetyWord::getRiskLevel)
                .orderByAsc(AiSafetyWord::getId));
        if (list.isEmpty()) {
            // 词库被清空视为异常配置，抛出让 SafetyGuard 回退内置清单
            throw new IllegalStateException("安全词库为空");
        }
        cache = list;
        expireAt = now + TTL_MS;
        return list;
    }

    public void invalidate() {
        cache = null;
    }

    // ---------------------------------------------------------------- 词条管理
    public PageResult<AiSafetyWord> page(String keyword, String category, Integer enabled,
                                         long page, long pageSize) {
        LambdaQueryWrapper<AiSafetyWord> w = new LambdaQueryWrapper<AiSafetyWord>()
                .orderByDesc(AiSafetyWord::getRiskLevel).orderByDesc(AiSafetyWord::getId);
        if (StringUtils.hasText(keyword)) w.like(AiSafetyWord::getWord, keyword);
        if (StringUtils.hasText(category)) w.eq(AiSafetyWord::getCategory, category);
        if (enabled != null) w.eq(AiSafetyWord::getEnabled, enabled);
        Page<AiSafetyWord> r = wordMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(r.getRecords(), r.getTotal(), page, pageSize);
    }

    @Transactional
    public Long create(AiSafetyWord word, Long adminId) {
        validate(word);
        if (wordMapper.selectCount(new LambdaQueryWrapper<AiSafetyWord>()
                .eq(AiSafetyWord::getWord, word.getWord().trim())) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该词已存在");
        }
        word.setWord(word.getWord().trim());
        word.setEnabled(word.getEnabled() == null ? 1 : word.getEnabled());
        word.setRiskLevel(word.getRiskLevel() == null ? 2 : word.getRiskLevel());
        word.setCategory(StringUtils.hasText(word.getCategory()) ? word.getCategory() : "OTHER");
        word.setCreateBy(adminId);
        word.setCreateTime(LocalDateTime.now());
        wordMapper.insert(word);
        invalidate();
        return word.getId();
    }

    @Transactional
    public void update(Long id, AiSafetyWord req) {
        AiSafetyWord w = wordMapper.selectById(id);
        if (w == null) throw new BusinessException(ResultCode.NOT_FOUND, "词条不存在");
        validate(req);
        w.setWord(req.getWord().trim());
        w.setCategory(req.getCategory());
        w.setRiskLevel(req.getRiskLevel());
        w.setWhitelistPhrase(req.getWhitelistPhrase());
        w.setEnabled(req.getEnabled());
        w.setNote(req.getNote());
        wordMapper.updateById(w);
        invalidate();
    }

    @Transactional
    public void toggle(Long id) {
        AiSafetyWord w = wordMapper.selectById(id);
        if (w == null) throw new BusinessException(ResultCode.NOT_FOUND, "词条不存在");
        w.setEnabled(w.getEnabled() != null && w.getEnabled() == 1 ? 0 : 1);
        wordMapper.updateById(w);
        invalidate();
    }

    @Transactional
    public void delete(Long id) {
        wordMapper.deleteById(id);
        invalidate();
    }

    // ---------------------------------------------------------------- 拦截记录
    public PageResult<AiSafetyLog> pageLog(Integer reviewStatus, long page, long pageSize) {
        LambdaQueryWrapper<AiSafetyLog> w = new LambdaQueryWrapper<AiSafetyLog>()
                .orderByDesc(AiSafetyLog::getId);
        if (reviewStatus != null) w.eq(AiSafetyLog::getReviewStatus, reviewStatus);
        Page<AiSafetyLog> r = logMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(r.getRecords(), r.getTotal(), page, pageSize);
    }

    /** reviewStatus: 1 拦截正确 / 2 误拦（误拦时可一键把词条设为白名单备注） */
    @Transactional
    public void reviewLog(Long id, Integer reviewStatus, String note, Long reviewerId) {
        AiSafetyLog log = logMapper.selectById(id);
        if (log == null) throw new BusinessException(ResultCode.NOT_FOUND, "拦截记录不存在");
        log.setReviewStatus(reviewStatus);
        log.setReviewNote(note);
        log.setReviewerId(reviewerId);
        logMapper.updateById(log);
    }

    public Map<String, Object> stats() {
        long total = wordMapper.selectCount(null);
        long enabled = wordMapper.selectCount(new LambdaQueryWrapper<AiSafetyWord>()
                .eq(AiSafetyWord::getEnabled, 1));
        long pending = logMapper.selectCount(new LambdaQueryWrapper<AiSafetyLog>()
                .eq(AiSafetyLog::getReviewStatus, 0));
        return Map.of("total", total, "enabled", enabled, "pendingReview", pending);
    }

    private void validate(AiSafetyWord w) {
        if (w == null || !StringUtils.hasText(w.getWord())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "词条不能为空");
        }
        if (w.getRiskLevel() != null && (w.getRiskLevel() < 1 || w.getRiskLevel() > 3)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "风险等级只能是 1~3");
        }
    }
}
