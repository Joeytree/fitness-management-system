package com.fitness.controller;

import com.fitness.common.Result;
import com.fitness.entity.AiHandoff;
import com.fitness.security.RequireLogin;
import com.fitness.security.UserContext;
import com.fitness.service.AiLoopService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户端：答案反馈 + 转人工
 */
@RestController
@RequestMapping("/api/ai/qa")
@RequireLogin
@RequiredArgsConstructor
public class AiQaAssistController {

    private final AiLoopService loopService;

    @PostMapping("/feedback")
    public Result<Void> feedback(@RequestBody Map<String, Object> body) {
        Long logId = toLong(body.get("logId"));
        Integer type = body.get("type") == null ? null : Integer.valueOf(String.valueOf(body.get("type")));
        loopService.feedback(UserContext.getUserId(), logId, type,
                (String) body.get("reasonCode"), (String) body.get("content"));
        return Result.ok();
    }

    @PostMapping("/handoff")
    public Result<Map<String, Object>> handoff(@RequestBody Map<String, Object> body) {
        Long id = loopService.handoff(UserContext.getUserId(), toLong(body.get("logId")),
                (String) body.get("reason"));
        return Result.ok(Map.of("handoffId", id));
    }

    @GetMapping("/handoff/mine")
    public Result<List<AiHandoff>> mine() {
        return Result.ok(loopService.myHandoffs(UserContext.getUserId()));
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        try {
            return Long.valueOf(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }
}
