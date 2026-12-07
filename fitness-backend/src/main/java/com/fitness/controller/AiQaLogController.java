package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.entity.AiQaLog;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.service.AiQaLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端：AI 问答审计（明细 + 引用详情）
 */
@RestController
@RequestMapping("/api/admin/ai/qa")
@RequireAdmin
@RequiredArgsConstructor
public class AiQaLogController {

    private final AiQaLogService logService;

    @GetMapping("/log")
    @RequirePermission({"ai:qa:view", "ai:stat:view"})
    public Result<PageResult<AiQaLog>> page(@RequestParam(required = false) Long userId,
                                            @RequestParam(required = false) Integer answerType,
                                            @RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(logService.page(userId, answerType, page, pageSize));
    }

    @GetMapping("/log/{id}")
    @RequirePermission({"ai:qa:view", "ai:stat:view"})
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(logService.detail(id));
    }
}
