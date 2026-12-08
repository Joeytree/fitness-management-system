package com.fitness.service;

import com.fitness.mapper.AdminWorkbenchMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 管理员工作台聚合：单接口返回指标 / 待办 / 7 日趋势。
 * 单字段失败只降级该字段为 null，不整体 500（改造书 6.2 约束）。
 */
@Service
@RequiredArgsConstructor
public class AdminWorkbenchService {

    private static final Logger log = LoggerFactory.getLogger(AdminWorkbenchService.class);
    private static final int TREND_DAYS = 7;

    private final AdminWorkbenchMapper mapper;
    private final AdminService adminService;

    public Map<String, Object> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userTotal", safe("userTotal", mapper::countUsers));
        data.put("courseTotal", safe("courseTotal", mapper::countCourses));
        data.put("aiQa7d", safe("aiQa7d", () -> mapper.countAiQa(TREND_DAYS)));

        Map<String, Long> review = safe("pendingReview", adminService::pendingCountOverview);
        long coursePending = review == null ? 0 : nz(review.get("course"));
        long momentPending = review == null ? 0 : nz(review.get("moment"));
        long actionPending = review == null ? 0 : nz(review.get("action"));
        data.put("pendingReview", review == null ? null : coursePending + momentPending + actionPending);

        Map<String, Object> todo = new LinkedHashMap<>();
        todo.put("reviewCourse", review == null ? null : coursePending);
        todo.put("reviewMoment", review == null ? null : momentPending);
        todo.put("reviewAction", review == null ? null : actionPending);
        todo.put("aiFeedback", safe("aiFeedback", mapper::countAiFeedbackPending));
        todo.put("aiHandoff", safe("aiHandoff", mapper::countAiHandoffPending));
        todo.put("coachApply", safe("coachApply", mapper::countCoachApplyPending));
        todo.put("coachBooking", safe("coachBooking", mapper::countCoachBookingPending));
        data.put("todo", todo);

        Map<String, Object> trend = new LinkedHashMap<>();
        trend.put("aiQa", safe("aiQaTrend", () -> mapper.aiQaTrend(TREND_DAYS)));
        trend.put("newUser", safe("newUserTrend", () -> mapper.newUserTrend(TREND_DAYS)));
        data.put("trend", trend);

        data.put("updatedAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        return data;
    }

    /** 任一子项异常只降级为 null，不影响其他字段 */
    private <T> T safe(String name, Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (Exception e) {
            log.warn("工作台指标 {} 计算失败：{}", name, e.getMessage());
            return null;
        }
    }

    private long nz(Long v) {
        return v == null ? 0 : v;
    }
}
