package com.fitness.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 看板聚合查询（全部下推到 SQL，不捞全表） */
public interface AiStatMapper {

    @Select("SELECT COUNT(*) FROM ai_qa_log")
    long totalQa();

    @Select("SELECT COUNT(*) FROM ai_qa_log WHERE DATE(create_time) = CURDATE()")
    long todayQa();

    @Select("SELECT COUNT(*) FROM ai_qa_log WHERE answer_type = 1")
    long directHit();

    @Select("SELECT COUNT(*) FROM ai_qa_log WHERE answer_type = 4")
    long rejected();

    @Select("SELECT ROUND(AVG(latency_ms)) FROM ai_qa_log")
    Double avgLatency();

    @Select("SELECT answer_type AS type, COUNT(*) AS cnt FROM ai_qa_log GROUP BY answer_type ORDER BY answer_type")
    List<Map<String, Object>> typeDistribution();

    @Select("""
            SELECT DATE(create_time) AS d, COUNT(*) AS total,
                   SUM(CASE WHEN answer_type = 1 THEN 1 ELSE 0 END) AS hit
            FROM ai_qa_log
            WHERE create_time >= DATE_SUB(CURDATE(), INTERVAL #{days} DAY)
            GROUP BY DATE(create_time) ORDER BY d
            """)
    List<Map<String, Object>> trend(@Param("days") int days);

    @Select("SELECT SUM(CASE WHEN feedback = 1 THEN 1 ELSE 0 END) AS useful, " +
            "SUM(CASE WHEN feedback = 2 THEN 1 ELSE 0 END) AS useless FROM ai_qa_log")
    Map<String, Object> feedbackStat();

    @Select("SELECT COUNT(*) FROM ai_qa_feedback WHERE status = 0")
    long pendingFeedback();

    @Select("SELECT COUNT(*) FROM ai_unknown_question WHERE status = 0")
    long pendingUnknown();

    @Select("SELECT COUNT(*) FROM ai_handoff WHERE status IN (0, 1)")
    long pendingHandoff();

    @Select("SELECT COUNT(*) FROM ai_safety_log")
    long safetyBlocked();

    @Select("SELECT question, ask_count AS askCount FROM ai_unknown_question " +
            "ORDER BY ask_count DESC, last_time DESC LIMIT 5")
    List<Map<String, Object>> topUnknown();

    @Select("SELECT COUNT(*) FROM knowledge_qa WHERE status = 1")
    long publishedQa();

    @Select("SELECT COUNT(*) FROM knowledge_qa")
    long totalQaKnowledge();

    @Select("SELECT COUNT(*) FROM knowledge_chunk WHERE status = 1")
    long activeChunks();

    @Select("SELECT COUNT(*) FROM knowledge_doc WHERE status = 2")
    long publishedDocs();
}
