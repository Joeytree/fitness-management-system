package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 安全词库 */
@Data
@TableName("ai_safety_word")
public class AiSafetyWord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String word;
    /** INJURY/MEDICINE/DIET/MINOR/PREGNANCY/OTHER */
    private String category;
    /** 1低 2中 3高 */
    private Integer riskLevel;
    private String whitelistPhrase;
    private Integer enabled;
    private String note;
    private Long createBy;
    private LocalDateTime createTime;
}
