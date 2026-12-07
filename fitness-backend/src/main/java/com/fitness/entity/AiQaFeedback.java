package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 答案反馈与纠错 */
@Data
@TableName("ai_qa_feedback")
public class AiQaFeedback {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long logId;
    private Long userId;
    /** 1有用 2无用 3纠错 */
    private Integer type;
    private String reasonCode;
    private String content;
    /** 0待处理 1已采纳 2已忽略 */
    private Integer status;
    private Long handlerId;
    private LocalDateTime handleTime;
    private String handleNote;
    private LocalDateTime createTime;
}
