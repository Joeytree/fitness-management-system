package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.entity.AiConfig;
import com.fitness.mapper.AiConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ai_config 参数读取（30 秒缓存），缺省值兜底。
 */
@Service
@RequiredArgsConstructor
public class AiConfigService {

    private final AiConfigMapper mapper;
    private volatile Map<String, String> cache;
    private volatile long expireAt;

    private Map<String, String> all() {
        long now = System.currentTimeMillis();
        if (cache != null && expireAt > now) return cache;
        Map<String, String> map = new HashMap<>();
        try {
            List<AiConfig> rows = mapper.selectList(new LambdaQueryWrapper<>());
            rows.forEach(r -> map.put(r.getCfgKey(), r.getCfgValue()));
        } catch (Exception ignored) {
        }
        cache = map;
        expireAt = now + 30_000L;
        return map;
    }

    public int getInt(String key, int def) {
        try {
            return Integer.parseInt(all().getOrDefault(key, String.valueOf(def)).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public double getDouble(String key, double def) {
        try {
            return Double.parseDouble(all().getOrDefault(key, String.valueOf(def)).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public void invalidate() {
        cache = null;
    }
}
