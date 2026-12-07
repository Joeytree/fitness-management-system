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
                   p.id AS profileId, p.avatar, p.specialties, p.years, p.certificates, p.intro,
                   p.max_students AS maxStudents, p.accept_status AS acceptStatus,
                   p.audit_status AS auditStatus, p.audit_note AS auditNote,
                   (SELECT COUNT(*) FROM coach_student cs WHERE cs.coach_id = a.id AND cs.status = 1) AS studentCount
            FROM admin a
            JOIN role r ON r.id = a.role_id AND r.code = 'COACH'
            LEFT JOIN coach_profile p ON p.coach_id = a.id
            <where>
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

}
