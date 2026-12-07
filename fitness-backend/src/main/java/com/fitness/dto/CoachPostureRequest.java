package com.fitness.dto;

import lombok.Data;

/**
 * 学员提交动作姿势点评请求
 */
@Data
public class CoachPostureRequest {

    /** 媒体类型 1图片/2视频 */
    private Integer mediaType;
    /** 媒体 URL 列表（逗号分隔） */
    private String mediaUrls;
    private String description;
}
