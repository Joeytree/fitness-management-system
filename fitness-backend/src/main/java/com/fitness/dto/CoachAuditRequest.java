package com.fitness.dto;

import lombok.Data;

/** 超管审核：status 1通过 / 2驳回 */
@Data
public class CoachAuditRequest {
    private Integer status;
    private String note;
}
