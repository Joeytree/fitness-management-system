package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 评测运行结果 */
@Data
@TableName("ai_eval_run")
public class AiEvalRun {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer total;
    private Integer passed;
    private BigDecimal passRate;
    private BigDecimal hitRate;
    private BigDecimal rejectRate;
    private Integer avgMs;
    private String detail;
    private Long operatorId;
    private LocalDateTime createTime;
}
