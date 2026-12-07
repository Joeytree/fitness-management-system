package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识条目版本快照
 */
@Data
@TableName("ai_qa_version")
public class AiQaVersion {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long qaId;
    private Integer version;
    /** JSON: question/answer/keywords/synonyms/source/category */
    private String snapshot;
    private Long editorId;
    private LocalDateTime createTime;
}
