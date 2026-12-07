package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 安全拦截记录 */
@Data
@TableName("ai_safety_log")
public class AiSafetyLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String question;
    private String hitWord;
    private Integer layer;
    private Integer blocked;
    private Integer appeal;
    private Integer reviewStatus;
    private String reviewNote;
    private Long reviewerId;
    private LocalDateTime createTime;
}
