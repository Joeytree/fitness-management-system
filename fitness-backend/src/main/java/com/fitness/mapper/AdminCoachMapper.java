package com.fitness.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 教练档案列表（admin + coach_profile 联查，分页/筛选下推到 SQL） */
public interface AdminCoachMapper {

    @Select("""
            <script>
            SELECT a.id AS coachId, a.username, a.nickname, a.status AS accountStatus,
                   a.create_time AS createTime,
                   p.id AS profileId, p.avatar, p.specialties, p.years, p.certificates, p.intro,
                   p.max_students AS maxStudents, p.accept_status AS acceptStatus,
                   p.audit_status AS auditStatus, p.audit_note AS auditNote,
                   (SELECT COUNT(*) FROM coach_student cs WHERE cs.coach_id = a.id AND cs.status = 1) AS studentCount
            FROM admin a
            JOIN role r ON r.id = a.role_id AND r.code = 'COACH'
            LEFT JOIN coach_profile p ON p.coach_id = a.id
            <where>
              a.deleted = 0
              <if test="keyword != null and keyword != ''">
                AND (a.nickname LIKE CONCAT('%', #{keyword}, '%') OR a.username LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="auditStatus != null"> AND IFNULL(p.audit_status, 0) = #{auditStatus} </if>
              <if test="acceptStatus != null"> AND IFNULL(p.accept_status, 1) = #{acceptStatus} </if>
            </where>
            ORDER BY a.id DESC
            LIMIT #{offset}, #{size}
            </script>
            """)
    List<Map<String, Object>> pageProfiles(@Param("keyword") String keyword,
                                           @Param("auditStatus") Integer auditStatus,
                                           @Param("acceptStatus") Integer acceptStatus,
                                           @Param("offset") long offset,
                                           @Param("size") long size);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM admin a
            JOIN role r ON r.id = a.role_id AND r.code = 'COACH'
            LEFT JOIN coach_profile p ON p.coach_id = a.id
            <where>
              a.deleted = 0
              <if test="keyword != null and keyword != ''">
                AND (a.nickname LIKE CONCAT('%', #{keyword}, '%') OR a.username LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="auditStatus != null"> AND IFNULL(p.audit_status, 0) = #{auditStatus} </if>
              <if test="acceptStatus != null"> AND IFNULL(p.accept_status, 1) = #{acceptStatus} </if>
            </where>
            </script>
            """)
    long countProfiles(@Param("keyword") String keyword,
                       @Param("auditStatus") Integer auditStatus,
                       @Param("acceptStatus") Integer acceptStatus);

    @Select("""
            SELECT a.id AS coachId, a.username, a.nickname, a.status AS accountStatus,
                   a.create_time AS createTime,
                   p.id AS profileId, p.avatar, p.specialties, p.years, p.certificates, p.intro,
                   p.max_students AS maxStudents, p.accept_status AS acceptStatus,
                   p.audit_status AS auditStatus, p.audit_note AS auditNote,
                   (SELECT COUNT(*) FROM coach_student cs WHERE cs.coach_id = a.id AND cs.status = 1) AS studentCount
            FROM admin a
            LEFT JOIN coach_profile p ON p.coach_id = a.id
            WHERE a.id = #{coachId}
            """)
    Map<String, Object> profileOf(@Param("coachId") Long coachId);

    @Select("""
            <script>
            SELECT u.id AS userId, u.nickname, u.phone, u.goal, u.level,
                   (SELECT MAX(tr.start_time) FROM training_record tr WHERE tr.user_id = u.id) AS lastTrain
            FROM user u
            WHERE u.status = 1 AND u.deleted = 0
              AND NOT EXISTS (SELECT 1 FROM coach_student cs WHERE cs.student_id = u.id AND cs.status = 1)
              AND EXISTS (SELECT 1 FROM training_record tr WHERE tr.user_id = u.id
                          AND tr.start_time &gt;= DATE_SUB(NOW(), INTERVAL 30 DAY))
            <if test="keyword != null and keyword != ''">
              AND (u.nickname LIKE CONCAT('%', #{keyword}, '%') OR u.phone LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY lastTrain DESC
            LIMIT #{offset}, #{size}
            </script>
            """)
    List<Map<String, Object>> unassigned(@Param("keyword") String keyword,
                                         @Param("offset") long offset, @Param("size") long size);

    @Select("""
            <script>
            SELECT COUNT(*)
            FROM user u
            WHERE u.status = 1
              AND NOT EXISTS (SELECT 1 FROM coach_student cs WHERE cs.student_id = u.id AND cs.status = 1)
              AND EXISTS (SELECT 1 FROM training_record tr WHERE tr.user_id = u.id
                          AND tr.start_time &gt;= DATE_SUB(NOW(), INTERVAL 30 DAY))
            <if test="keyword != null and keyword != ''">
              AND (u.nickname LIKE CONCAT('%', #{keyword}, '%') OR u.phone LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            </script>
            """)
    long countUnassigned(@Param("keyword") String keyword);

    @Select("""
            SELECT a.id AS coachId, a.nickname AS coachName, u.id AS studentId, u.nickname AS studentName,
                   u.phone, cs.group_name AS groupName, cs.create_time AS bindTime
            FROM coach_student cs
            JOIN admin a ON a.id = cs.coach_id AND a.deleted = 0
            JOIN user u ON u.id = cs.student_id AND u.deleted = 0
            WHERE cs.status = 1
            ORDER BY a.id, cs.id
            """)
    List<Map<String, Object>> assignedAll();

    /** 绩效：按周期聚合 5 项指标（口径见方案第六节） */
    @Select("""
            <script>
            SELECT a.id AS coachId, a.nickname AS coachName, a.username,
                   IFNULL(p.max_students, 50) AS maxStudents,
                   IFNULL(p.accept_status, 1) AS acceptStatus,
                   IFNULL(p.audit_status, 0) AS auditStatus,
                   (SELECT COUNT(*) FROM coach_student cs
                     WHERE cs.coach_id = a.id AND cs.status = 1) AS studentCount,
                   (SELECT COUNT(DISTINCT tr.user_id)
                      FROM training_record tr
                      JOIN coach_student cs2 ON cs2.student_id = tr.user_id
                                           AND cs2.coach_id = a.id AND cs2.status = 1
                     WHERE tr.start_time &gt;= DATE_SUB(NOW(), INTERVAL #{days} DAY)
                       AND (IFNULL(tr.duration, 0) &gt; 0 OR IFNULL(tr.calorie, 0) &gt; 0)) AS activeCount,
                   (SELECT COUNT(*)
                      FROM training_record tr2
                      JOIN coach_student cs3 ON cs3.student_id = tr2.user_id
                                           AND cs3.coach_id = a.id AND cs3.status = 1
                     WHERE tr2.start_time &gt;= DATE_SUB(NOW(), INTERVAL #{days} DAY)) AS trainCount,
                   (SELECT ROUND(AVG(TIMESTAMPDIFF(MINUTE, f.create_time, f.reply_time)) / 60, 1)
                      FROM coach_feedback f
                     WHERE f.coach_id = a.id AND f.reply_time IS NOT NULL
                       AND f.create_time &gt;= DATE_SUB(NOW(), INTERVAL #{days} DAY)) AS avgReplyHours,
                   (SELECT COUNT(*) FROM coach_feedback f2
                     WHERE f2.coach_id = a.id AND f2.reply IS NULL) AS pendingReply,
                   (SELECT ROUND(AVG(f3.rating), 1) FROM coach_feedback f3
                     WHERE f3.coach_id = a.id AND f3.rating IS NOT NULL) AS avgRating,
                   (SELECT COUNT(*) FROM coach_feedback f4
                     WHERE f4.coach_id = a.id AND f4.rating IS NOT NULL) AS ratingCount,
                   (SELECT COUNT(*) FROM coach_booking b
                     WHERE b.coach_id = a.id AND b.status = 3) AS bookingDone,
                   (SELECT COUNT(*) FROM coach_booking b2
                     WHERE b2.coach_id = a.id AND b2.status = 4) AS bookingNoShow,
                   (SELECT COUNT(*) FROM coach_booking b3
                      JOIN coach_schedule s3 ON s3.id = b3.schedule_id
                     WHERE b3.coach_id = a.id AND b3.status = 1
                       AND s3.schedule_date &lt; CURDATE()) AS bookingMissing,
                   (SELECT COUNT(*) FROM coach_student cs4
                     WHERE cs4.coach_id = a.id AND cs4.status = 1
                       AND DATEDIFF(NOW(), IFNULL(
                         (SELECT MAX(tr3.start_time) FROM training_record tr3
                           WHERE tr3.user_id = cs4.student_id), cs4.create_time)) &gt;= 7) AS riskCount
            FROM admin a
            JOIN role r ON r.id = a.role_id AND r.code = 'COACH'
            LEFT JOIN coach_profile p ON p.coach_id = a.id
            WHERE a.deleted = 0
            <if test="coachId != null"> AND a.id = #{coachId} </if>
            ORDER BY studentCount DESC, a.id
            </script>
            """)
    List<Map<String, Object>> perfList(@Param("days") int days, @Param("coachId") Long coachId);

    /** 单教练训练量趋势（别名避开保留字 date/count） */
    @Select("""
            SELECT DATE(tr.start_time) AS d, COUNT(*) AS c
            FROM training_record tr
            JOIN coach_student cs ON cs.student_id = tr.user_id
                                 AND cs.coach_id = #{coachId} AND cs.status = 1
            WHERE tr.start_time >= DATE_SUB(NOW(), INTERVAL #{days} DAY)
            GROUP BY DATE(tr.start_time)
            ORDER BY DATE(tr.start_time)
            """)
    List<Map<String, Object>> perfTrend(@Param("coachId") Long coachId, @Param("days") int days);

}
