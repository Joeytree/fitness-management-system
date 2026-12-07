package com.fitness.dto;

import lombok.Data;

/**
 * 教练发消息请求
 */
@Data
public class CoachMessageSendRequest {

    private Long studentId;
    private String content;
    private String image;
}
