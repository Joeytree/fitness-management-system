package com.fitness.dto;

import lombok.Data;

/**
 * 发消息请求（学员发给教练）
 */
@Data
public class CoachMessageRequest {

    private String content;
    private String image;
}
