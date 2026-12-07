package com.fitness.controller;

import com.fitness.agent.llm.AiProviderPresets;
import com.fitness.common.Result;
import com.fitness.dto.AiModelConfigRequest;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.service.AiModelConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端：AI 模型配置（多家国产模型 + Key 加密存储 + 连通性测试）
 */
@RestController
@RequestMapping("/api/admin/ai/model")
@RequireAdmin
@RequirePermission({"ai:model", "ai:config:view"})
@RequiredArgsConstructor
public class AiModelConfigController {

    private final AiModelConfigService service;

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.ok(service.list());
    }

    @GetMapping("/presets")
    public Result<List<AiProviderPresets.Preset>> presets() {
        return Result.ok(service.presets());
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestBody AiModelConfigRequest req) {
        return Result.ok(Map.of("id", service.create(req)));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody AiModelConfigRequest req) {
        service.update(id, req);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.ok();
    }

    @PostMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        service.setDefault(id);
        return Result.ok();
    }

    @PostMapping("/{id}/status")
    public Result<Void> toggle(@PathVariable Long id, @RequestParam(required = false) Integer status) {
        service.toggle(id, status);
        return Result.ok();
    }

    @PostMapping("/{id}/test")
    public Result<Map<String, Object>> test(@PathVariable Long id) {
        return Result.ok(service.test(id));
    }

    @PostMapping("/test")
    public Result<Map<String, Object>> testDraft(@RequestBody AiModelConfigRequest req) {
        return Result.ok(service.testDraft(req));
    }
}
