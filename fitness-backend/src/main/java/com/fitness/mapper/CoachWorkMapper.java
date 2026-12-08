package com.fitness.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 教练工作台 / 风险学员 / 预约列表聚合查询。
 * 口径见《教练模块提升方案》第六节，排除空会话（duration 与 calorie 均为 0）。
 */
@Mapper
public interface CoachWorkMapper {

    /** 工作台指标一次性聚合 */
    @Select("""
            SELECT
              (SELECT COUNT(*) FROM coach_student cs
                WHERE cs.coach_id = #{coachId} AND cs.status = 1) AS studentCount,
              (SELECT COUNT(DISTINCT tr.user_id)
                 FROM training_record tr
                 JOIN coach_student cs2 ON cs2.student_id = tr.user_id
                                      AND cs2.coach_id = #{coachId} AND cs2.status = 1
                WHERE tr.start_time >= DATE_SUB(NOW(), INTERVAL 7 DAY)
                  AND (IFNULL(tr.duration, 0) > 0 OR IFNULL(tr.calorie, 0) > 0)) AS activeCount,
              (SELECT COUNT(*)
                 FROM training_record tr2
                 JOIN coach_student cs3 ON cs3.student_id = tr2.user_id
                                       AND cs3.coach_id = #{coachId} AND cs3.status = 1
                WHERE tr2.start_time >= DATE_SUB(NOW(), INTERVAL 7 DAY)) AS trainCount,
              (SELECT COUNT(*) FROM coach_student cs4
                WHERE cs4.coach_id = #{coachId} AND cs4.status = 0) AS pendingApply,
              (SELECT COUNT(*) FROM coach_feedback f
                 JOIN coach_student cs5 ON cs5.student_id = f.student_id
                                       AND cs5.coach_id = #{coachId} AND cs5.status = 1
                WHERE f.reply IS NULL AND f.create_time >= DATE_SUB(NOW(), INTERVAL 7 DAY)) AS pendingReply,
              (SELECT COUNT(*) FROM coach_feedback f2
                 WHERE f2.coach_id = #{coachId} AND f2.reply IS NULL) AS pendingReplyAll,
              (SELECT COUNT(*) FROM coach_posture p
                 WHERE p.coach_id = #{coachId} AND p.reply IS NULL) AS pendingPosture,
              (SELECT COUNT(*) FROM coach_booking b
                 JOIN coach_schedule s ON s.id = b.schedule_id
                WHERE b.coach_id = #{coachId} AND s.schedule_date = CURDATE()
                  AND b.status IN (0, 1)) AS todayBooking,
              (SELECT COUNT(*) FROM coach_booking b2
                WHERE b2.coach_id = #{coachId} AND b2.status = 0) AS pendingBooking
            """)
    Map<String, Object> dashboard(@Param("coachId") Long coachId);

    /** 风险学员：最近训练距今 >= 7 天，无记录从绑定日起算 */
    @Select("""
            SELECT cs.student_id AS studentId, u.nickname, u.phone, u.avatar,
                   cs.create_time AS bindTime, IFNULL(cs.group_name, '') AS groupName,
                   (SELECT MAX(tr.start_time) FROM training_record tr
                     WHERE tr.user_id = cs.student_id) AS lastTrain,
                   DATEDIFF(NOW(), IFNULL(
                     (SELECT MAX(tr2.start_time) FROM training_record tr2
                       WHERE tr2.user_id = cs.student_id), cs.create_time)) AS daysNoTrain
            FROM coach_student cs
            JOIN user u ON u.id = cs.student_id
            WHERE cs.coach_id = #{coachId} AND cs.status = 1
            HAVING daysNoTrain >= 7
            ORDER BY daysNoTrain DESC
            """)
    List<Map<String, Object>> riskStudents(@Param("coachId") Long coachId);

    /** 教练端预约列表（含学员与时段信息） */
    @Select("""
            <script>
            SELECT b.id AS bookingId, b.status, b.user_note AS userNote, b.coach_note AS coachNote,
                   b.rating, b.create_time AS createTime,
                   s.id AS scheduleId, s.schedule_date AS scheduleDate, s.start_time AS startTime,
                   s.end_time AS endTime, s.capacity, s.remark,
                   b.user_id AS userId, u.nickname, u.phone, u.avatar
            FROM coach_booking b
            JOIN coach_schedule s ON s.id = b.schedule_id
            JOIN user u ON u.id = b.user_id
            WHERE b.coach_id = #{coachId}
            <if test="status != null"> AND b.status = #{status} </if>
            ORDER BY s.schedule_date DESC, s.start_time DESC
            </script>
            """)
    List<Map<String, Object>> bookings(@Param("coachId") Long coachId, @Param("status") Integer status);
}
