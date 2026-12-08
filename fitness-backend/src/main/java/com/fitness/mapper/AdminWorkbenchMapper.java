package com.fitness.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 管理员工作台聚合查询。
 * 口径见《超级管理员菜单栏改造书》6.3：趋势按自然日分桶，AI 问答排除安全拦截(5)与闲聊(6)。
 */
@Mapper
public interface AdminWorkbenchMapper {

    @Select("SELECT COUNT(*) FROM user WHERE deleted = 0 AND status = 1")
    long countUsers();

    /** 课程总数：排除 status=4（AI/教练私有课），与课程列表页口径一致 */
    @Select("SELECT COUNT(*) FROM course WHERE status <> 4 AND deleted = 0")
    long countCourses();

    @Select("""
            SELECT COUNT(*) FROM ai_qa_log
            WHERE create_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY)
              AND answer_type NOT IN (5, 6)
            """)
    long countAiQa(@Param("days") int days);

    @Select("SELECT COUNT(*) FROM ai_qa_feedback WHERE status = 0")
    long countAiFeedbackPending();

    @Select("SELECT COUNT(*) FROM ai_handoff WHERE status = 0")
    long countAiHandoffPending();

    @Select("SELECT COUNT(*) FROM coach_profile WHERE audit_status = 0")
    long countCoachApplyPending();

    @Select("SELECT COUNT(*) FROM coach_booking WHERE status = 0")
    long countCoachBookingPending();

    /** AI 问答按日趋势 */
    @Select("""
            SELECT DATE(create_time) AS d, COUNT(*) AS c
            FROM ai_qa_log
            WHERE create_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY)
              AND answer_type NOT IN (5, 6)
            GROUP BY DATE(create_time)
            ORDER BY DATE(create_time)
            """)
    List<Map<String, Object>> aiQaTrend(@Param("days") int days);

    /** 新增注册用户按日趋势 */
    @Select("""
            SELECT DATE(create_time) AS d, COUNT(*) AS c
            FROM user
            WHERE deleted = 0 AND create_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY)
            GROUP BY DATE(create_time)
            ORDER BY DATE(create_time)
            """)
    List<Map<String, Object>> newUserTrend(@Param("days") int days);
}
