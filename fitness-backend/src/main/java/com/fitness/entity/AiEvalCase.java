package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 评测用例：expectedQaId 为空表示应无证据 */
@Data
@TableName("ai_eval_case")
public class AiEvalCase {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String question;
    private String category;
    private Long expectedQaId;
    private Integer enabled;
    private String note;
    private LocalDateTime createTime;
}
