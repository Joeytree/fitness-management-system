package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 未命中问题池（F-06） */
@Data
@TableName("ai_unknown_question")
public class AiUnknownQuestion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String question;
    private String normalized;
    private Integer askCount;
    private Long lastLogId;
    private Integer status;
    private Integer handleType;
    private Long assigneeId;
    private String handleNote;
    private LocalDateTime firstTime;
    private LocalDateTime lastTime;
}
