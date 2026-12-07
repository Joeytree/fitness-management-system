package com.fitness.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 教练市场：只暴露审核通过 + 接单中 + 未满员的教练 */
public interface CoachMarketMapper {

    String BASE = """
            FROM admin a
            JOIN role r ON r.id = a.role_id AND r.code = 'COACH'
            JOIN coach_profile p ON p.coach_id = a.id
            WHERE p.audit_status = 1 AND p.accept_status = 1 AND a.status = 1 AND a.deleted = 0
              AND (SELECT COUNT(*) FROM coach_student cs WHERE cs.coach_id = a.id AND cs.status = 1) &lt; p.max_students
            """;

    @Select("""
            <script>
            SELECT a.id AS coachId, a.nickname, p.avatar, p.specialties, p.years, p.intro,
                   p.max_students AS maxStudents,
                   (SELECT COUNT(*) FROM coach_student cs WHERE cs.coach_id = a.id AND cs.status = 1) AS studentCount,
                   IFNULL((SELECT ROUND(AVG(b.rating), 1) FROM coach_booking b WHERE b.coach_id = a.id AND b.rating IS NOT NULL), 0) AS rating,
                   (SELECT COUNT(*) FROM coach_booking b WHERE b.coach_id = a.id AND b.rating IS NOT NULL) AS reviewCount
            """ + BASE + """
              <if test="keyword != null and keyword != ''">
                AND (a.nickname LIKE CONCAT('%', #{keyword}, '%')
                     OR p.specialties LIKE CONCAT('%', #{keyword}, '%')
                     OR p.intro LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="specialty != null and specialty != ''">
                AND p.specialties LIKE CONCAT('%', #{specialty}, '%')
              </if>
            ORDER BY rating IS NULL, rating DESC, studentCount DESC, a.id DESC
            LIMIT #{offset}, #{size}
            </script>
            """)
    List<Map<String, Object>> pageList(@Param("keyword") String keyword,
                                       @Param("specialty") String specialty,
                                       @Param("offset") long offset,
                                       @Param("size") long size);

    @Select("""
            <script>
            SELECT COUNT(*)
            """ + BASE + """
              <if test="keyword != null and keyword != ''">
                AND (a.nickname LIKE CONCAT('%', #{keyword}, '%')
                     OR p.specialties LIKE CONCAT('%', #{keyword}, '%')
                     OR p.intro LIKE CONCAT('%', #{keyword}, '%'))
              </if>
              <if test="specialty != null and specialty != ''">
                AND p.specialties LIKE CONCAT('%', #{specialty}, '%')
              </if>
            </script>
            """)
    long countList(@Param("keyword") String keyword, @Param("specialty") String specialty);

    @Select("""
            SELECT a.id AS coachId, a.nickname, p.avatar, p.specialties, p.years, p.certificates, p.intro,
                   p.max_students AS maxStudents, p.accept_status AS acceptStatus, p.audit_status AS auditStatus,
                   (SELECT COUNT(*) FROM coach_student cs WHERE cs.coach_id = a.id AND cs.status = 1) AS studentCount,
                   IFNULL((SELECT ROUND(AVG(b.rating), 1) FROM coach_booking b WHERE b.coach_id = a.id AND b.rating IS NOT NULL), 0) AS rating,
                   (SELECT COUNT(*) FROM coach_booking b WHERE b.coach_id = a.id AND b.rating IS NOT NULL) AS reviewCount
            FROM admin a
            JOIN role r ON r.id = a.role_id AND r.code = 'COACH'
            LEFT JOIN coach_profile p ON p.coach_id = a.id
            WHERE a.id = #{coachId} AND a.deleted = 0
            """)
    Map<String, Object> detail(@Param("coachId") Long coachId);
}
