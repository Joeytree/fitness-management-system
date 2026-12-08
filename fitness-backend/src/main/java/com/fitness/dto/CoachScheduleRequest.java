package com.fitness.dto;

import lombok.Data;

/** 教练排期新增/修改入参 */
@Data
public class CoachScheduleRequest {
    /** yyyy-MM-dd */
    private String date;
    /** HH:mm */
    private String start;
    /** HH:mm */
    private String end;
    private Integer capacity;
    private String remark;
    /** 修改时用于关闭：0可约 2已关闭 */
    private Integer status;
}
