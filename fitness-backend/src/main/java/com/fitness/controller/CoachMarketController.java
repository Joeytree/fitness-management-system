package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.security.RequireLogin;
import com.fitness.security.UserContext;
import com.fitness.service.CoachMarketService;
import lombok.RequiredArgsConstructor;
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
 * 学员端：教练市场（与 /api/coach 的 @RequireCoach 完全隔离）
 */
@RestController
@RequestMapping("/api/coach-market")
@RequireLogin
@RequiredArgsConstructor
public class CoachMarketController {

    private final CoachMarketService marketService;

    @GetMapping("/list")
    public Result<PageResult<Map<String, Object>>> list(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String specialty,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(marketService.page(keyword, specialty, page, pageSize));
    }

    @GetMapping("/apply/mine")
    public Result<List<Map<String, Object>>> myApply() {
        return Result.ok(marketService.myApply(UserContext.getUserId()));
    }

    @PostMapping("/apply")
    public Result<Map<String, Object>> apply(@RequestBody Map<String, Object> body) {
        Long coachId = body.get("coachId") == null ? null : Long.valueOf(String.valueOf(body.get("coachId")));
        if (coachId == null) return Result.fail("缺少教练");
        String note = (String) body.get("note");
        return Result.ok(Map.of("id", marketService.apply(UserContext.getUserId(), coachId, note)));
    }

    @GetMapping("/booking/mine")
    public Result<List<Map<String, Object>>> myBookings() {
        return Result.ok(marketService.myBookings(UserContext.getUserId()));
    }

    @PostMapping("/booking")
    public Result<Map<String, Object>> book(@RequestBody Map<String, Object> body) {
        Long scheduleId = body.get("scheduleId") == null ? null : Long.valueOf(String.valueOf(body.get("scheduleId")));
        if (scheduleId == null) return Result.fail("缺少时段");
        String note = (String) body.get("note");
        return Result.ok(Map.of("id", marketService.book(UserContext.getUserId(), scheduleId, note)));
    }

    @PutMapping("/booking/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        marketService.cancel(UserContext.getUserId(), id);
        return Result.ok();
    }

    @PostMapping("/booking/{id}/rating")
    public Result<Void> rate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer rating = body.get("rating") == null ? null : Integer.valueOf(String.valueOf(body.get("rating")));
        marketService.rate(UserContext.getUserId(), id, rating, (String) body.get("note"));
        return Result.ok();
    }

    @GetMapping("/{coachId}/schedule")
    public Result<List<Map<String, Object>>> schedules(@PathVariable Long coachId) {
        return Result.ok(marketService.schedules(coachId));
    }

    @GetMapping("/{coachId}")
    public Result<Map<String, Object>> detail(@PathVariable Long coachId) {
        return Result.ok(marketService.detail(coachId, UserContext.getUserId()));
    }
}
