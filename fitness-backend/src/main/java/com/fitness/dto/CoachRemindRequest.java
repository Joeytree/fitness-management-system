package com.fitness.dto;

import lombok.Data;

import java.util.List;

/** 批量催练入参 */
@Data
public class CoachRemindRequest {
    private List<Long> studentIds;
    /** care 关心 / plan 计划提醒 / invite 约课邀约 */
    private String template;
    /** 自定义文案，<=100 字；与 template 二选一 */
    private String content;
}
