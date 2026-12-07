package com.fitness.dto;

import lombok.Data;

/**
 * 教练邀请学员请求（手机号或用户 ID 二选一）
 */
@Data
public class CoachInviteRequest {

    private String phone;
    private Long studentId;
}
