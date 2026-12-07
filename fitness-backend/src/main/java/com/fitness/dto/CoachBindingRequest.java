package com.fitness.dto;

import lombok.Data;

/**
 * 学员处理教练邀请请求（接受/拒绝）
 */
@Data
public class CoachBindingRequest {

    private Long coachId;
}
