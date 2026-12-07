package com.fitness.controller;

import com.fitness.common.Result;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.service.AiStatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端：AI 数据看板
 */
@RestController
@RequestMapping("/api/admin/ai/stat")
@RequireAdmin
@RequiredArgsConstructor
public class AiStatController {

    private final AiStatService statService;

    @GetMapping("/dashboard")
    @RequirePermission({"ai:stat:view", "ai:qa:view"})
    public Result<Map<String, Object>> dashboard(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(statService.dashboard(days));
    }
}
