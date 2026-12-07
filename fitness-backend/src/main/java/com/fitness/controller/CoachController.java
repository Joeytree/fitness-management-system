package com.fitness.controller;

import com.fitness.common.PageResult;
import com.fitness.common.Result;
import com.fitness.dto.CoachCyclePlanRequest;
import com.fitness.dto.CoachGroupRequest;
import com.fitness.dto.CoachInviteRequest;
import com.fitness.dto.CoachMessageSendRequest;
import com.fitness.dto.CoachPlanAssignRequest;
import com.fitness.dto.CoachPlanRequest;
import com.fitness.dto.CoachReplyRequest;
import com.fitness.entity.CoachFeedback;
import com.fitness.entity.CoachMessage;
import com.fitness.entity.CoachPosture;
import com.fitness.entity.TrainingPlan;
import com.fitness.entity.TrainingRecord;
import com.fitness.security.RequireCoach;
import com.fitness.security.UserContext;
import com.fitness.service.CoachService;
import jakarta.validation.Valid;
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

import java.util.List;
import java.util.Map;

/**
 * 教练端接口（PC 端教练身份，鉴权 @RequireCoach）
 */
@RestController
@RequestMapping("/api/coach")
@RequireCoach
@RequiredArgsConstructor
public class CoachController {

    private final CoachService coachService;

    // ---- 学员管理 ----

    // ---------------- 学员申请（教练端处理） ----------------
    @GetMapping("/apply")
    public Result<List<Map<String, Object>>> applies() {
        return Result.ok(coachService.marketApplies(UserContext.getUserId()));
    }

    @PutMapping("/apply/{id}/accept")
    public Result<Void> acceptApply(@PathVariable Long id) {
        coachService.handleMarketApply(UserContext.getUserId(), id, true);
        return Result.ok();
    }

    @PutMapping("/apply/{id}/reject")
    public Result<Void> rejectApply(@PathVariable Long id) {
        coachService.handleMarketApply(UserContext.getUserId(), id, false);
        return Result.ok();
    }

    // ---------------- 我的档案 ----------------
    @GetMapping("/profile")
    public Result<Map<String, Object>> profile() {
        return Result.ok(coachService.myProfile(UserContext.getUserId()));
    }

    @PutMapping("/profile")
    public Result<Void> submitProfile(@RequestBody com.fitness.dto.CoachProfileRequest req) {
        coachService.submitProfile(UserContext.getUserId(), req);
        return Result.ok();
    }

    @GetMapping("/student")
    public Result<PageResult<Map<String, Object>>> listStudents(@RequestParam(required = false) String keyword,
                                                                @RequestParam(required = false) String group,
                                                                @RequestParam(defaultValue = "1") long page,
                                                                @RequestParam(defaultValue = "20") long pageSize) {
        return Result.ok(coachService.listStudents(UserContext.getUserId(), keyword, group, page, pageSize));
    }

    @PostMapping("/student/invite")
    public Result<Void> invite(@RequestBody CoachInviteRequest req) {
        coachService.invite(UserContext.getUserId(), req.getPhone(), req.getStudentId());
        return Result.ok();
    }

    @GetMapping("/student/{studentId}")
    public Result<Map<String, Object>> studentProfile(@PathVariable Long studentId) {
        return Result.ok(coachService.getStudentProfile(UserContext.getUserId(), studentId));
    }

    @PutMapping("/student/{studentId}/group")
    public Result<Void> setGroup(@PathVariable Long studentId, @RequestBody CoachGroupRequest req) {
        coachService.setGroup(UserContext.getUserId(), studentId, req.getGroupName());
        return Result.ok();
    }

    @DeleteMapping("/student/{studentId}")
    public Result<Void> removeStudent(@PathVariable Long studentId) {
        coachService.removeStudent(UserContext.getUserId(), studentId);
        return Result.ok();
    }

    // ---- 计划管理 ----

    @GetMapping("/plan/template")
    public Result<List<TrainingPlan>> listTemplates() {
        return Result.ok(coachService.listTemplates(UserContext.getUserId()));
    }

    @PostMapping("/plan/template")
    public Result<TrainingPlan> createTemplate(@Valid @RequestBody CoachPlanRequest req) {
        return Result.ok(coachService.createTemplate(UserContext.getUserId(), req));
    }

    @PutMapping("/plan/template/{id}")
    public Result<TrainingPlan> updateTemplate(@PathVariable Long id, @Valid @RequestBody CoachPlanRequest req) {
        return Result.ok(coachService.updateTemplate(UserContext.getUserId(), id, req));
    }

    @DeleteMapping("/plan/template/{id}")
    public Result<Void> deleteTemplate(@PathVariable Long id) {
        coachService.deleteTemplate(UserContext.getUserId(), id);
        return Result.ok();
    }

    @PostMapping("/plan/assign")
    public Result<List<Map<String, Object>>> assign(@Valid @RequestBody CoachPlanAssignRequest req) {
        return Result.ok(coachService.assign(UserContext.getUserId(), req));
    }

    @GetMapping("/plan")
    public Result<List<Map<String, Object>>> listAssigned(@RequestParam(required = false) Long studentId) {
        return Result.ok(coachService.listAssigned(UserContext.getUserId(), studentId));
    }

    @PutMapping("/plan/{id}")
    public Result<TrainingPlan> adjustPlan(@PathVariable Long id, @Valid @RequestBody CoachPlanRequest req) {
        return Result.ok(coachService.adjustPlan(UserContext.getUserId(), id, req));
    }

    @PostMapping("/plan/generate")
    public Result<Map<String, Object>> generateCyclePlan(@Valid @RequestBody CoachCyclePlanRequest req) {
        return Result.ok(coachService.generateCyclePlan(UserContext.getUserId(), req.getStudentId(),
                req.getGoal(), req.getLevel(), req.getWeeks(), req.getEquipment()));
    }

    // ---- 训练监督 ----

    @GetMapping("/supervise/record")
    public Result<List<TrainingRecord>> superviseRecord(@RequestParam Long studentId) {
        return Result.ok(coachService.listRecords(UserContext.getUserId(), studentId));
    }

    @GetMapping("/supervise/checkin")
    public Result<Map<String, Object>> superviseCheckin(@RequestParam Long studentId) {
        return Result.ok(coachService.checkin(UserContext.getUserId(), studentId));
    }

    @GetMapping("/supervise/complete")
    public Result<Map<String, Object>> superviseComplete(@RequestParam Long studentId,
                                                         @RequestParam(required = false) Long planId) {
        return Result.ok(coachService.completeRate(UserContext.getUserId(), studentId, planId));
    }

    // ---- 沟通反馈 ----

    @GetMapping("/feedback")
    public Result<List<CoachFeedback>> listFeedback(@RequestParam(required = false) Long studentId) {
        return Result.ok(coachService.listFeedback(UserContext.getUserId(), studentId));
    }

    @PostMapping("/feedback/{id}/reply")
    public Result<Void> replyFeedback(@PathVariable Long id, @RequestBody CoachReplyRequest req) {
        coachService.replyFeedback(UserContext.getUserId(), id, req.getReply());
        return Result.ok();
    }

    @GetMapping("/message")
    public Result<List<CoachMessage>> listMessages(@RequestParam Long studentId) {
        return Result.ok(coachService.listMessages(UserContext.getUserId(), studentId));
    }

    @PostMapping("/message")
    public Result<Void> sendMessage(@RequestBody CoachMessageSendRequest req) {
        coachService.sendMessage(UserContext.getUserId(), req.getStudentId(), req.getContent(), req.getImage());
        return Result.ok();
    }

    @GetMapping("/posture")
    public Result<List<CoachPosture>> listPostures(@RequestParam(required = false) Long studentId) {
        return Result.ok(coachService.listPostures(UserContext.getUserId(), studentId));
    }

    @PostMapping("/posture/{id}/reply")
    public Result<Void> replyPosture(@PathVariable Long id, @RequestBody CoachReplyRequest req) {
        coachService.replyPosture(UserContext.getUserId(), id, req.getReply(), req.getReplyImage());
        return Result.ok();
    }
}
