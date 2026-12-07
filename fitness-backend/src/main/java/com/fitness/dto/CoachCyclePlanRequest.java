package com.fitness.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 教练生成周期化学习计划请求（复用 AI 私教规则引擎）
 */
@Data
public class CoachCyclePlanRequest {

    @NotNull
    private Long studentId;

    /** 目标，缺省取学员画像 */
    private Integer goal;

    /** 水平 1-3，缺省取学员画像 */
    private Integer level;

    /** 周数 1-12，默认 4 */
    private Integer weeks;

    /** 可用器械（可选） */
    private List<String> equipment;
}
