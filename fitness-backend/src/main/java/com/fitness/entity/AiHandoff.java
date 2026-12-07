package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** AI 问答转人工工单 */
@Data
@TableName("ai_handoff")
public class AiHandoff {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long logId;
    private Long userId;
    private Long coachId;
    private String question;
    private String aiAnswer;
    private String coachAnswer;
    /** 0待接 1处理中 2已回复 3已关闭 */
    private Integer status;
    private Long messageId;
    private LocalDateTime createTime;
    private LocalDateTime replyTime;
}
