package com.fitness.dto;

import lombok.Data;

/** 教练端提交档案（不含审核字段与服务上限） */
@Data
public class CoachProfileRequest {
    private String avatar;
    private String specialties;
    private Integer years;
    private String certificates;
    private String intro;
}
