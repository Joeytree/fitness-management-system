package com.fitness.controller;

import com.fitness.agent.knowledge.ChunkHit;
import com.fitness.agent.knowledge.KnowledgeRetriever;
import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.dto.KnowledgeQaRequest;
import com.fitness.entity.AiQaVersion;
import com.fitness.entity.KnowledgeDoc;
import com.fitness.entity.KnowledgeQa;
import com.fitness.security.RequireAdmin;
import com.fitness.security.RequirePermission;
import com.fitness.security.UserContext;
import com.fitness.service.KnowledgeDocService;
import com.fitness.service.KnowledgeQaService;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端：AI 知识库（检索调试 / 条目管理 / 文档导入）
 */
@RestController
@RequestMapping("/api/admin/ai/knowledge")
@RequireAdmin
@RequiredArgsConstructor
public class AiKnowledgeController {

    private final KnowledgeRetriever retriever;
    private final KnowledgeQaService qaService;
    private final KnowledgeDocService docService;

    // ---------------------------------------------------------------- 检索
    @GetMapping("/retrieve")
    @RequirePermission("ai:knowledge:view")
    public Result<Map<String, Object>> retrieve(@RequestParam String q,
                                                @RequestParam(required = false) Integer topK,
                                                @RequestParam(required = false) Double minScore) {
        KnowledgeRetriever.Result r = retriever.retrieve(q, topK, minScore);
        List<Map<String, Object>> hits = r.hits().stream().map(h -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("chunkId", h.getId());
            m.put("sourceType", h.getSourceType());
            m.put("sourceId", h.getSourceId());
            m.put("title", h.getTitle());
            m.put("score", h.getScore());
            m.put("confidence", h.confidence());
            m.put("preview", preview(h.getContent()));
            return m;
        }).toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("query", q);
        data.put("hasEvidence", r.hasEvidence());
        data.put("topConfidence", r.topConfidence());
        data.put("hits", hits);
        return Result.ok(data);
    }

    @GetMapping("/stats")
    @RequirePermission("ai:stat:view")
    public Result<Map<String, Object>> stats() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("categories", qaService.categories());
        return Result.ok(data);
    }

    @GetMapping("/categories")
    @RequirePermission("ai:knowledge:view")
    public Result<List<Map<String, Object>>> categories() {
        return Result.ok(qaService.categories());
    }

    // ---------------------------------------------------------------- F-10 生命周期
    @GetMapping("/lifecycle")
    @RequirePermission({"ai:knowledge:view", "ai:knowledge:review"})
    public Result<Map<String, Object>> lifecycle(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(qaService.lifecycleStats(days));
    }

    @GetMapping("/expiring")
    @RequirePermission({"ai:knowledge:view", "ai:knowledge:review"})
    public Result<PageResult<KnowledgeQa>> expiring(@RequestParam(defaultValue = "7") int days,
                                                    @RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(qaService.expiring(days, page, pageSize));
    }

    @PutMapping("/qa/{id}/due")
    @RequirePermission({"ai:knowledge:edit", "ai:knowledge:review"})
    public Result<Void> setDue(@PathVariable Long id,
                               @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                               java.time.LocalDate date) {
        qaService.setReviewDue(id, date);
        return Result.ok();
    }

    @PutMapping("/qa/batch-due")
    @RequirePermission({"ai:knowledge:edit", "ai:knowledge:review"})
    public Result<Map<String, Object>> batchDue(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = ((List<Object>) body.getOrDefault("ids", List.of())).stream()
                .map(o -> Long.valueOf(String.valueOf(o))).toList();
        int days = body.get("days") == null ? 90 : Integer.parseInt(String.valueOf(body.get("days")));
        return Result.ok(Map.of("affected", qaService.postpone(ids, days)));
    }

    // ---------------------------------------------------------------- 知识条目
    @GetMapping("/qa")
    @RequirePermission("ai:knowledge:view")
    public Result<PageResult<KnowledgeQa>> qaPage(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) Integer status,
                                                  @RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(qaService.page(keyword, category, status, page, pageSize));
    }

    @GetMapping("/qa/{id}")
    @RequirePermission("ai:knowledge:view")
    public Result<KnowledgeQa> qaDetail(@PathVariable Long id) {
        return Result.ok(qaService.detail(id));
    }

    @PostMapping("/qa")
    @RequirePermission("ai:knowledge:edit")
    public Result<Map<String, Object>> qaCreate(@RequestBody KnowledgeQaRequest req) {
        return Result.ok(Map.of("id", qaService.create(req, UserContext.getUserId())));
    }

    @PutMapping("/qa/{id}")
    @RequirePermission("ai:knowledge:edit")
    public Result<Void> qaUpdate(@PathVariable Long id, @RequestBody KnowledgeQaRequest req) {
        qaService.update(id, req, UserContext.getUserId());
        return Result.ok();
    }

    @PutMapping("/qa/{id}/status")
    @RequirePermission({"ai:knowledge:edit", "ai:knowledge:review"})
    public Result<Void> qaStatus(@PathVariable Long id, @RequestParam Integer status) {
        qaService.changeStatus(id, status);
        return Result.ok();
    }

    @DeleteMapping("/qa/{id}")
    @RequirePermission("ai:knowledge:edit")
    public Result<Void> qaDelete(@PathVariable Long id) {
        qaService.delete(id);
        return Result.ok();
    }

    @GetMapping("/qa/{id}/versions")
    @RequirePermission("ai:knowledge:view")
    public Result<List<AiQaVersion>> qaVersions(@PathVariable Long id) {
        return Result.ok(qaService.versions(id));
    }

    @PostMapping("/qa/{id}/rollback")
    @RequirePermission("ai:knowledge:edit")
    public Result<Void> qaRollback(@PathVariable Long id, @RequestParam Integer version) {
        qaService.rollback(id, version, UserContext.getUserId());
        return Result.ok();
    }

    // ---------------------------------------------------------------- 文档
    @GetMapping("/doc")
    @RequirePermission("ai:knowledge:view")
    public Result<PageResult<KnowledgeDoc>> docPage(@RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String category,
                                                    @RequestParam(required = false) Integer status,
                                                    @RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "10") long pageSize) {
        return Result.ok(docService.page(keyword, category, status, page, pageSize));
    }

    @GetMapping("/doc/{id}")
    @RequirePermission("ai:knowledge:view")
    public Result<KnowledgeDoc> docDetail(@PathVariable Long id) {
        return Result.ok(docService.detail(id));
    }

    @PostMapping("/doc/upload")
    @RequirePermission("ai:knowledge:import")
    public Result<Map<String, Object>> docUpload(@RequestParam("file") MultipartFile file,
                                                 @RequestParam(required = false) String title,
                                                 @RequestParam(required = false) String category) {
        Long id = docService.upload(file, title, category, UserContext.getUserId());
        return Result.ok(Map.of("id", id));
    }

    @PutMapping("/doc/{id}/status")
    @RequirePermission({"ai:knowledge:review", "ai:knowledge:edit"})
    public Result<Void> docStatus(@PathVariable Long id, @RequestParam Integer status) {
        docService.changeStatus(id, status);
        return Result.ok();
    }

    @DeleteMapping("/doc/{id}")
    @RequirePermission("ai:knowledge:edit")
    public Result<Void> docDelete(@PathVariable Long id) {
        docService.delete(id);
        return Result.ok();
    }

    private String preview(String content) {
        if (content == null) return "";
        return content.length() <= 120 ? content : content.substring(0, 120) + "…";
    }
}
