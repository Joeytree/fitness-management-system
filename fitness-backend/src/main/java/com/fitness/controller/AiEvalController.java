package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.entity.AiEvalCase;
import com.fitness.entity.AiEvalRun;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.security.UserContext;
import com.fitness.service.AiEvalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端：F-14 评测集
 */
@RestController
@RequestMapping("/api/admin/ai/eval")
@RequireAdmin
@RequiredArgsConstructor
public class AiEvalController {

    private final AiEvalService evalService;

    @GetMapping("/case")
    @RequirePermission({"ai:qa:eval", "ai:qa:view", "ai:stat:view"})
    public Result<PageResult<AiEvalCase>> cases(@RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(evalService.pageCases(page, pageSize));
    }

    @PostMapping("/run")
    @RequirePermission({"ai:qa:eval", "ai:stat:view"})
    public Result<Map<String, Object>> run() {
        return Result.ok(evalService.run(UserContext.getUserId()));
    }

    @GetMapping("/latest")
    @RequirePermission({"ai:qa:eval", "ai:qa:view", "ai:stat:view"})
    public Result<AiEvalRun> latest() {
        return Result.ok(evalService.latest());
    }
}
