package com.fitness.controller;

import com.fitness.common.Result;
import com.fitness.dto.CoachBindingRequest;
import com.fitness.dto.CoachFeedbackRequest;
import com.fitness.dto.CoachMessageRequest;
import com.fitness.dto.CoachPostureRequest;
import com.fitness.entity.CoachFeedback;
import com.fitness.entity.CoachMessage;
import com.fitness.entity.CoachPosture;
import com.fitness.security.RequireLogin;
import com.fitness.security.UserContext;
import com.fitness.service.CoachService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 学员端教练相关接口（鉴权 @RequireLogin）
 */
@RestController
@RequestMapping("/api/coach/mine")
@RequireLogin
@RequiredArgsConstructor
public class CoachMineController {

    private final CoachService coachService;

    @GetMapping("/binding")
    public Result<Map<String, Object>> binding() {
        return Result.ok(coachService.getMyBinding(UserContext.getUserId()));
    }

    @PostMapping("/binding/accept")
    public Result<Void> accept(@RequestBody CoachBindingRequest req) {
        coachService.accept(UserContext.getUserId(), req.getCoachId());
        return Result.ok();
    }

    @PostMapping("/binding/reject")
    public Result<Void> reject(@RequestBody CoachBindingRequest req) {
        coachService.reject(UserContext.getUserId(), req.getCoachId());
        return Result.ok();
    }

    @DeleteMapping("/binding")
    public Result<Void> unbind() {
        coachService.unbind(UserContext.getUserId());
        return Result.ok();
    }

    @PostMapping("/feedback")
    public Result<Void> submitFeedback(@RequestBody CoachFeedbackRequest req) {
        coachService.submitFeedback(UserContext.getUserId(), req.getRecordId(), req.getDifficulty(), req.getContent());
        return Result.ok();
    }

    @GetMapping("/feedback")
    public Result<List<CoachFeedback>> myFeedback() {
        return Result.ok(coachService.listMyFeedback(UserContext.getUserId()));
    }

    @GetMapping("/unread")
    public Result<Map<String, Object>> unread() {
        return Result.ok(coachService.unreadCounts(UserContext.getUserId()));
    }

    @PutMapping("/messages/read")
    public Result<Void> markRead() {
        coachService.markAllRead(UserContext.getUserId());
        return Result.ok();
    }

    @GetMapping("/message")
    public Result<List<CoachMessage>> myMessages() {
        return Result.ok(coachService.listMyMessages(UserContext.getUserId()));
    }

    @PostMapping("/message")
    public Result<Void> sendMessage(@RequestBody CoachMessageRequest req) {
        coachService.sendMessageToCoach(UserContext.getUserId(), req.getContent(), req.getImage());
        return Result.ok();
    }

    @PostMapping("/posture")
    public Result<Void> submitPosture(@RequestBody CoachPostureRequest req) {
        coachService.submitPosture(UserContext.getUserId(), req.getMediaType(), req.getMediaUrls(), req.getDescription());
        return Result.ok();
    }

    @GetMapping("/posture")
    public Result<List<CoachPosture>> myPostures() {
        return Result.ok(coachService.listMyPostures(UserContext.getUserId()));
    }
}
