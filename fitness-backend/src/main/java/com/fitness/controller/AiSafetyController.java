package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.entity.AiSafetyLog;
import com.fitness.entity.AiSafetyWord;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.security.UserContext;
import com.fitness.service.AiSafetyService;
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

import java.util.Map;

/**
 * 管理端：安全词库与拦截复核（F-11）
 */
@RestController
@RequestMapping("/api/admin/ai/safety")
@RequireAdmin
@RequiredArgsConstructor
public class AiSafetyController {

    private final AiSafetyService safetyService;

    @GetMapping("/stats")
    @RequirePermission({"ai:config:view", "ai:config:safety"})
    public Result<Map<String, Object>> stats() {
        return Result.ok(safetyService.stats());
    }

    @GetMapping("/word")
    @RequirePermission({"ai:config:view", "ai:config:safety"})
    public Result<PageResult<AiSafetyWord>> page(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) Integer enabled,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(safetyService.page(keyword, category, enabled, page, pageSize));
    }

    @PostMapping("/word")
    @RequirePermission("ai:config:safety")
    public Result<Map<String, Object>> create(@RequestBody AiSafetyWord word) {
        return Result.ok(Map.of("id", safetyService.create(word, UserContext.getUserId())));
    }

    @PutMapping("/word/{id}")
    @RequirePermission("ai:config:safety")
    public Result<Void> update(@PathVariable Long id, @RequestBody AiSafetyWord word) {
        safetyService.update(id, word);
        return Result.ok();
    }

    @PostMapping("/word/{id}/toggle")
    @RequirePermission("ai:config:safety")
    public Result<Void> toggle(@PathVariable Long id) {
        safetyService.toggle(id);
        return Result.ok();
    }

    @DeleteMapping("/word/{id}")
    @RequirePermission("ai:config:safety")
    public Result<Void> delete(@PathVariable Long id) {
        safetyService.delete(id);
        return Result.ok();
    }

    @GetMapping("/log")
    @RequirePermission({"ai:config:view", "ai:config:safety"})
    public Result<PageResult<AiSafetyLog>> logs(@RequestParam(required = false) Integer reviewStatus,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(safetyService.pageLog(reviewStatus, page, pageSize));
    }

    @PutMapping("/log/{id}/review")
    @RequirePermission("ai:config:safety")
    public Result<Void> review(@PathVariable Long id,
                               @RequestParam Integer status,
                               @RequestParam(required = false) String note) {
        safetyService.reviewLog(id, status, note, UserContext.getUserId());
        return Result.ok();
    }
}
