package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fitness.agent.llm.AiProviderPresets;
import com.fitness.common.BusinessException;
import com.fitness.common.CryptoUtil;
import com.fitness.common.ResultCode;
import com.fitness.dto.AiModelConfigRequest;
import com.fitness.entity.AiModelConfig;
import com.fitness.mapper.AiModelConfigMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 模型配置：后台维护 Key / 地址 / 模型，运行时择优取用。
 * Key 用 AES-GCM 加密落库，接口只返回脱敏值。
 */
@Service
@RequiredArgsConstructor
public class AiModelConfigService {

    private final AiModelConfigMapper mapper;
    private final CryptoUtil cryptoUtil;
    private final ObjectMapper objectMapper;

    /** 运行时快照，避免每次对话都查库解密 */
    private volatile Runtime runtime;
    private volatile boolean loaded = false;

    public record Runtime(RestClient client, String apiKey, String model, double temperature,
                          int maxTokens, String provider, Long configId) {
    }

    // ---------------------------------------------------------------- 查询
    public List<Map<String, Object>> list() {
        List<AiModelConfig> rows = mapper.selectList(
                new LambdaQueryWrapper<AiModelConfig>().orderByDesc(AiModelConfig::getIsDefault)
                        .orderByDesc(AiModelConfig::getId));
        return rows.stream().map(this::toVo).toList();
    }

    public List<AiProviderPresets.Preset> presets() {
        return AiProviderPresets.ALL;
    }

    // ---------------------------------------------------------------- 写入
    @Transactional
    public Long create(AiModelConfigRequest req) {
        validate(req, true);
        AiModelConfig entity = new AiModelConfig();
        apply(entity, req, true);
        if (mapper.selectCount(new LambdaQueryWrapper<AiModelConfig>()
                .eq(AiModelConfig::getProvider, req.getProvider())
                .eq(AiModelConfig::getModel, req.getModel())) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该供应商下已存在同名模型配置");
        }
        entity.setIsDefault(mapper.selectCount(null) == 0 ? 1 : 0);
        mapper.insert(entity);
        if (entity.getIsDefault() == 1) clearDefaultExcept(entity.getId());
        invalidate();
        return entity.getId();
    }

    @Transactional
    public void update(Long id, AiModelConfigRequest req) {
        AiModelConfig entity = require(id);
        validate(req, false);
        apply(entity, req, false);
        mapper.updateById(entity);
        invalidate();
    }

    @Transactional
    public void delete(Long id) {
        AiModelConfig entity = require(id);
        mapper.deleteById(id);
        if (entity.getIsDefault() != null && entity.getIsDefault() == 1) {
            AiModelConfig next = mapper.selectList(new LambdaQueryWrapper<AiModelConfig>()
                    .eq(AiModelConfig::getStatus, 1).orderByAsc(AiModelConfig::getId)
                    .last("limit 1")).stream().findFirst().orElse(null);
            if (next != null) {
                next.setIsDefault(1);
                mapper.updateById(next);
            }
        }
        invalidate();
    }

    @Transactional
    public void setDefault(Long id) {
        require(id);
        mapper.update(null, new LambdaUpdateWrapper<AiModelConfig>()
                .set(AiModelConfig::getIsDefault, 0));
        AiModelConfig target = new AiModelConfig();
        target.setId(id);
        target.setIsDefault(1);
        mapper.updateById(target);
        invalidate();
    }

    public void toggle(Long id, Integer status) {
        AiModelConfig entity = require(id);
        entity.setStatus(status == null ? (entity.getStatus() == 1 ? 0 : 1) : status);
        mapper.updateById(entity);
        if (entity.getStatus() == 0 && entity.getIsDefault() == 1) {
            entity.setIsDefault(0);
            mapper.updateById(entity);
        }
        invalidate();
    }

    // ---------------------------------------------------------------- 连通性测试
    /** 测试已保存的配置；返回 {ok, latencyMs, message} */
    public Map<String, Object> test(Long id) {
        AiModelConfig entity = require(id);
        String key = cryptoUtil.decrypt(entity.getApiKeyCipher());
        Map<String, Object> result = probe(entity.getBaseUrl(), key, entity.getModel(),
                entity.getExtraHeaders(),
                entity.getTemperature() == null ? null : entity.getTemperature().doubleValue());
        entity.setLastTestOk(Boolean.TRUE.equals(result.get("ok")) ? 1 : 0);
        entity.setLastTestMsg(String.valueOf(result.get("message")));
        entity.setLastTestTime(LocalDateTime.now());
        mapper.updateById(entity);
        return result;
    }

    /** 测试未保存的表单（key 为空时回退到该条已存配置） */
    public Map<String, Object> testDraft(AiModelConfigRequest req) {
        String key = req.getApiKey();
        if (!StringUtils.hasText(key)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请先填写 API Key 再测试");
        }
        return probe(req.getBaseUrl(), key, req.getModel(), req.getExtraHeaders(), req.getTemperature());
    }

    private Map<String, Object> probe(String baseUrl, String key, String model,
                                     String extraHeaders, Double temperature) {
        Map<String, Object> out = new LinkedHashMap<>();
        long start = System.currentTimeMillis();
        try {
            RestClient client = buildClient(baseUrl);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("messages", List.of(Map.of("role", "user", "content", "ping")));
            body.put("temperature", temperature == null ? 0.0 : temperature);
            body.put("max_tokens", 8);
            var spec = client.post().uri("/chat/completions")
                    .header("Authorization", "Bearer " + key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);
            applyExtraHeaders(spec, extraHeaders);
            String resp = spec.retrieve().body(String.class);
            out.put("ok", resp != null && resp.contains("choices"));
            out.put("message", "连接成功");
        } catch (Exception e) {
            out.put("ok", false);
            out.put("message", rootMessage(e));
        }
        out.put("latencyMs", System.currentTimeMillis() - start);
        return out;
    }

    // ---------------------------------------------------------------- 运行时
    /** 当前启用且设为默认的配置；无则返回 null（上层回退 yml） */
    public Runtime active() {
        if (loaded && runtime != null) return runtime;
        synchronized (this) {
            if (loaded) return runtime;
            AiModelConfig cfg = mapper.selectList(new LambdaQueryWrapper<AiModelConfig>()
                    .eq(AiModelConfig::getIsDefault, 1).eq(AiModelConfig::getStatus, 1)
                    .last("limit 1")).stream().findFirst().orElse(null);
            if (cfg == null) {
                runtime = null;
                loaded = true;
                return null;
            }
            try {
                runtime = new Runtime(
                        buildClient(cfg.getBaseUrl()),
                        cryptoUtil.decrypt(cfg.getApiKeyCipher()),
                        cfg.getModel(),
                        cfg.getTemperature() == null ? 0.1 : cfg.getTemperature().doubleValue(),
                        cfg.getMaxTokens() == null ? 800 : cfg.getMaxTokens(),
                        cfg.getProvider(),
                        cfg.getId());
            } catch (Exception e) {
                runtime = null;
            }
            loaded = true;
            return runtime;
        }
    }

    public void invalidate() {
        synchronized (this) {
            runtime = null;
            loaded = false;
        }
    }

    // ---------------------------------------------------------------- 内部
    private RestClient buildClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(40000);
        return RestClient.builder().baseUrl(trimSlash(baseUrl)).requestFactory(factory).build();
    }

    private static String trimSlash(String url) {
        if (url == null) return "";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url.trim();
    }

    private void applyExtraHeaders(RestClient.RequestHeadersSpec<?> spec, String extraHeaders) {
        if (!StringUtils.hasText(extraHeaders)) return;
        try {
            Map<String, String> headers = objectMapper.readValue(extraHeaders, new TypeReference<>() {
            });
            headers.forEach(spec::header);
        } catch (Exception ignored) {
            // 非法 JSON 忽略，避免阻断调用
        }
    }

    private void clearDefaultExcept(Long keepId) {
        mapper.update(null, new LambdaUpdateWrapper<AiModelConfig>()
                .set(AiModelConfig::getIsDefault, 0)
                .ne(AiModelConfig::getId, keepId));
    }

    private AiModelConfig require(Long id) {
        AiModelConfig entity = mapper.selectById(id);
        if (entity == null) throw new BusinessException(ResultCode.NOT_FOUND, "模型配置不存在");
        return entity;
    }

    private void validate(AiModelConfigRequest req, boolean requireKey) {
        if (!StringUtils.hasText(req.getBaseUrl())) throw new BusinessException(ResultCode.BAD_REQUEST, "请填写接口地址");
        if (!StringUtils.hasText(req.getModel())) throw new BusinessException(ResultCode.BAD_REQUEST, "请填写模型名");
        if (!StringUtils.hasText(req.getName())) throw new BusinessException(ResultCode.BAD_REQUEST, "请填写配置名称");
        if (requireKey && !StringUtils.hasText(req.getApiKey())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请填写 API Key");
        }
        if (req.getMaxTokens() != null && (req.getMaxTokens() < 16 || req.getMaxTokens() > 8192)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "max_tokens 需在 16~8192 之间");
        }
    }

    private void apply(AiModelConfig entity, AiModelConfigRequest req, boolean isNew) {
        entity.setName(req.getName());
        entity.setProvider(StringUtils.hasText(req.getProvider()) ? req.getProvider() : "custom");
        entity.setBaseUrl(trimSlash(req.getBaseUrl()));
        entity.setModel(req.getModel());
        if (StringUtils.hasText(req.getApiKey())) {
            entity.setApiKeyCipher(cryptoUtil.encrypt(req.getApiKey().trim()));
            entity.setApiKeyMask(cryptoUtil.mask(req.getApiKey().trim()));
        }
        entity.setTemperature(BigDecimal.valueOf(req.getTemperature() == null ? 0.1 : req.getTemperature()));
        entity.setMaxTokens(req.getMaxTokens() == null ? 800 : req.getMaxTokens());
        entity.setExtraHeaders(req.getExtraHeaders());
        entity.setRemark(req.getRemark());
        if (req.getStatus() != null) entity.setStatus(req.getStatus());
        if (isNew && entity.getStatus() == null) entity.setStatus(1);
    }

    private Map<String, Object> toVo(AiModelConfig e) {
        Map<String, Object> vo = new LinkedHashMap<>();
        vo.put("id", e.getId());
        vo.put("name", e.getName());
        vo.put("provider", e.getProvider());
        vo.put("baseUrl", e.getBaseUrl());
        vo.put("model", e.getModel());
        vo.put("apiKeyMask", e.getApiKeyMask());
        vo.put("temperature", e.getTemperature());
        vo.put("maxTokens", e.getMaxTokens());
        vo.put("extraHeaders", e.getExtraHeaders());
        vo.put("isDefault", e.getIsDefault());
        vo.put("status", e.getStatus());
        vo.put("lastTestOk", e.getLastTestOk());
        vo.put("lastTestMsg", e.getLastTestMsg());
        vo.put("lastTestTime", e.getLastTestTime());
        vo.put("remark", e.getRemark());
        vo.put("createTime", e.getCreateTime());
        return vo;
    }

    private String rootMessage(Exception e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        String msg = t.getMessage();
        if (msg == null) msg = e.getClass().getSimpleName();
        if (msg.length() > 180) msg = msg.substring(0, 180);
        return msg;
    }
}
