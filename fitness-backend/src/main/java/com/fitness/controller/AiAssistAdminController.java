package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.entity.AiHandoff;
import com.fitness.entity.AiQaFeedback;
import com.fitness.entity.AiUnknownQuestion;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.security.UserContext;
import com.fitness.service.AiLoopService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理端：反馈处理 / 未命中池 / 人工工单（A 方案：教练用 COACH 账号登录处理）
 */
@RestController
@RequestMapping("/api/admin/ai")
@RequireAdmin
@RequiredArgsConstructor
public class AiAssistAdminController {

    private final AiLoopService loopService;

    // ---------------- 反馈
    @GetMapping("/qa/feedback")
    @RequirePermission({"ai:qa:view", "ai:qa:feedback", "ai:stat:view"})
    public Result<PageResult<AiQaFeedback>> feedbackPage(@RequestParam(required = false) Integer status,
                                                         @RequestParam(defaultValue = "1") long page,
                                                         @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(loopService.pageFeedback(status, page, pageSize));
    }

    @PutMapping("/qa/feedback/{id}/handle")
    @RequirePermission("ai:qa:feedback")
    public Result<Map<String, Object>> handleFeedback(@PathVariable Long id,
                                                      @RequestParam Integer status,
                                                      @RequestParam(required = false) String note) {
        Long qaId = loopService.handleFeedback(id, status, UserContext.getUserId(), note);
        return Result.ok(qaId == null ? Map.of() : Map.of("qaId", qaId));
    }

    // ---------------- 未命中池
    @GetMapping("/unknown")
    @RequirePermission({"ai:qa:view", "ai:qa:feedback", "ai:stat:view"})
    public Result<PageResult<AiUnknownQuestion>> unknownPage(@RequestParam(required = false) Integer status,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(loopService.pageUnknown(status, page, pageSize));
    }

    @PutMapping("/unknown/{id}/handle")
    @RequirePermission({"ai:qa:feedback", "ai:knowledge:edit"})
    public Result<Map<String, Object>> handleUnknown(@PathVariable Long id,
                                                     @RequestParam Integer handleType,
                                                     @RequestParam(required = false) String note) {
        Long created = loopService.handleUnknown(id, handleType, UserContext.getUserId(), note);
        return Result.ok(created == null ? Map.of() : Map.of("createdId", created));
    }

    // ---------------- 工单
    @GetMapping("/handoff")
    @RequirePermission({"ai:qa:handoff", "ai:qa:view", "ai:stat:view"})
    public Result<PageResult<AiHandoff>> handoffPage(@RequestParam(required = false) Integer status,
                                                     @RequestParam(defaultValue = "1") long page,
                                                     @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(loopService.pageHandoff(status, page, pageSize));
    }

    @PutMapping("/handoff/{id}/accept")
    @RequirePermission("ai:qa:handoff")
    public Result<Void> accept(@PathVariable Long id) {
        loopService.acceptHandoff(id, UserContext.getUserId());
        return Result.ok();
    }

    @PutMapping("/handoff/{id}/reply")
    @RequirePermission("ai:qa:handoff")
    public Result<Void> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        loopService.replyHandoff(id, body.get("answer"), UserContext.getUserId());
        return Result.ok();
    }

    @PutMapping("/handoff/{id}/close")
    @RequirePermission("ai:qa:handoff")
    public Result<Void> close(@PathVariable Long id) {
        loopService.closeHandoff(id);
        return Result.ok();
    }
}
