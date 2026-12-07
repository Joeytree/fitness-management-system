package com.fitness.dto;

import lombok.Data;

/**
 * 学员提交训练反馈请求
 */
@Data
public class CoachFeedbackRequest {

    private Long recordId;
    /** 自评难度 1偏简单/2适中/3偏难 */
    private Integer difficulty;
    private String content;
}
