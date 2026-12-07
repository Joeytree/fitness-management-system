package com.fitness.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 教练指派计划请求：从模板复制 或 直接给计划内容，指派给多个学员
 */
@Data
public class CoachPlanAssignRequest {

    /** 从模板复制（与 planDetail 二选一） */
    private Long templateId;

    /** 直接新建计划内容（与 templateId 二选一） */
    private CoachPlanRequest planDetail;

    @NotEmpty(message = "请选择至少一名学员")
    private List<Long> studentIds;
}
