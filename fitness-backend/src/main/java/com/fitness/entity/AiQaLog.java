package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** AI 问答明细（F-08 可观测性底座） */
@Data
@TableName("ai_qa_log")
public class AiQaLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String sessionId;
    private String question;
    private String answer;
    /** 1知识命中 2RAG生成 3规则兜底 4拒答 5安全拦截 6闲聊 */
    private Integer answerType;
    private String intent;
    private String hitQaIds;
    private String hitChunkIds;
    private BigDecimal topScore;
    private BigDecimal confidence;
    private Integer cited;
    private String model;
    private String promptVersion;
    private Integer latencyMs;
    private Integer firstByteMs;
    private Integer tokenIn;
    private Integer tokenOut;
    private Integer feedback;
    private Integer handoff;
    private LocalDateTime createTime;
}
