package com.fitness.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 知识条目创建/更新入参
 */
@Data
public class KnowledgeQaRequest {
    private String category;
    private String question;
    private String answer;
    private String keywords;
    private String synonyms;
    private String tags;
    private String source;
    private Integer status;
    private Long ownerId;
    private LocalDate reviewDue;
}
