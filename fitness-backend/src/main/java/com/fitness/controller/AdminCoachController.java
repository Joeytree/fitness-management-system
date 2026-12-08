package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.dto.CoachAuditRequest;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.security.UserContext;
import com.fitness.service.AdminCoachService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 超管：教练档案与资质审核
 */
@RestController
@RequestMapping("/api/admin/coach")
@RequireAdmin
@RequiredArgsConstructor
public class AdminCoachController {

    private final AdminCoachService adminCoachService;

    @GetMapping("/profile")
    @RequirePermission({"coach:profile:view", "coach:perf:view"})
    public Result<PageResult<Map<String, Object>>> page(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) Integer auditStatus,
                                                        @RequestParam(required = false) Integer acceptStatus,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(adminCoachService.page(keyword, auditStatus, acceptStatus, page, pageSize));
    }

    @GetMapping("/profile/{coachId}")
    @RequirePermission({"coach:profile:view", "coach:perf:view"})
    public Result<Map<String, Object>> detail(@PathVariable Long coachId) {
        return Result.ok(adminCoachService.detail(coachId));
    }

    @PutMapping("/profile/{coachId}")
    @RequirePermission("coach:profile:edit")
    public Result<Void> update(@PathVariable Long coachId, @RequestBody Map<String, Object> body) {
        adminCoachService.updateLimit(coachId, body);
        return Result.ok();
    }

    @PutMapping("/profile/{coachId}/audit")
    @RequirePermission("coach:profile:audit")
    public Result<Void> audit(@PathVariable Long coachId, @RequestBody CoachAuditRequest req) {
        adminCoachService.audit(coachId, req, UserContext.getUserId());
        return Result.ok();
    }

    // ---------------- 学员分配与转移 ----------------
    @GetMapping("/student/unassigned")
    @RequirePermission("coach:assign:exec")
    public Result<PageResult<Map<String, Object>>> unassigned(@RequestParam(required = false) String keyword,
                                                              @RequestParam(defaultValue = "1") long page,
                                                              @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(adminCoachService.unassigned(keyword, page, pageSize));
    }

    @GetMapping("/student/assigned")
    @RequirePermission("coach:assign:exec")
    public Result<java.util.List<Map<String, Object>>> assigned() {
        return Result.ok(adminCoachService.assigned());
    }

    @PostMapping("/student/assign")
    @RequirePermission("coach:assign:exec")
    public Result<Map<String, Object>> assign(@RequestBody Map<String, Object> body) {
        Long coachId = toLong(body.get("coachId"));
        @SuppressWarnings("unchecked")
        java.util.List<Long> ids = ((java.util.List<Object>) body.getOrDefault("userIds", java.util.List.of()))
                .stream().map(o -> Long.valueOf(String.valueOf(o))).toList();
        return Result.ok(Map.of("affected", adminCoachService.assign(coachId, ids, (String) body.get("note"), UserContext.getUserId())));
    }

    @PostMapping("/student/transfer")
    @RequirePermission("coach:assign:exec")
    public Result<Map<String, Object>> transfer(@RequestBody Map<String, Object> body) {
        Long coachId = toLong(body.get("coachId"));
        @SuppressWarnings("unchecked")
        java.util.List<Long> ids = ((java.util.List<Object>) body.getOrDefault("userIds", java.util.List.of()))
                .stream().map(o -> Long.valueOf(String.valueOf(o))).toList();
        return Result.ok(Map.of("affected", adminCoachService.transfer(coachId, ids, UserContext.getUserId())));
    }

    // ---------------- 绩效看板（P1-4） ----------------
    @GetMapping("/perf")
    @RequirePermission("coach:perf:view")
    public Result<java.util.List<Map<String, Object>>> perf(@RequestParam(required = false) Integer days,
                                                            @RequestParam(required = false) Long coachId) {
        return Result.ok(adminCoachService.perf(days == null ? 30 : days, coachId));
    }

    @GetMapping("/perf/{coachId}")
    @RequirePermission("coach:perf:view")
    public Result<Map<String, Object>> perfDetail(@PathVariable Long coachId,
                                                  @RequestParam(required = false) Integer days) {
        return Result.ok(adminCoachService.perfDetail(coachId, days == null ? 30 : days));
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        try { return Long.valueOf(String.valueOf(v)); } catch (Exception e) { return null; }    }
}
