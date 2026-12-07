package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.entity.Course;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.service.AiCourseGovernService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理端：AI 生成课程治理
 */
@RestController
@RequestMapping("/api/admin/ai/course")
@RequireAdmin
@RequiredArgsConstructor
public class AiCourseGovernController {

    private final AiCourseGovernService governService;

    @GetMapping
    @RequirePermission({"ai:course:govern", "ai:stat:view"})
    public Result<PageResult<Course>> page(@RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String category,
                                           @RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(governService.page(keyword, category, page, pageSize));
    }

    @PostMapping("/{id}/adopt")
    @RequirePermission("ai:course:govern")
    public Result<Void> adopt(@PathVariable Long id) {
        governService.adopt(id);
        return Result.ok();
    }

    @PostMapping("/adopt-batch")
    @RequirePermission("ai:course:govern")
    public Result<Map<String, Object>> adoptBatch(@RequestBody Map<String, List<Long>> body) {
        return Result.ok(Map.of("affected", governService.adoptBatch(body.get("ids"))));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("ai:course:govern")
    public Result<Void> delete(@PathVariable Long id) {
        governService.delete(id);
        return Result.ok();
    }

    @PostMapping("/delete-batch")
    @RequirePermission("ai:course:govern")
    public Result<Map<String, Object>> deleteBatch(@RequestBody Map<String, List<Long>> body) {
        return Result.ok(Map.of("affected", governService.deleteBatch(body.get("ids"))));
    }
}
