package com.fitness.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 教练计划模板 / 计划内容（按课程粒度）
 */
@Data
public class CoachPlanRequest {

    @NotBlank(message = "计划名称不能为空")
    private String name;

    private Integer goal;
    private Integer level;
    private String tags;

    @NotEmpty(message = "请至少选择一门课程")
    private List<CourseItem> courses;

    @Data
    public static class CourseItem {
        @NotNull
        private Long courseId;
        /** 训练天序号（1-7） */
        private Integer dayNo;
        /** 周次（周期计划用 1-12；单周模板为 null） */
        private Integer week;
        private Integer sort;
    }
}
