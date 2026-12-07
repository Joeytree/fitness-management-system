package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识切片（FAQ 与文档共用检索单元）
 */
@Data
@TableName("knowledge_chunk")
public class KnowledgeChunk {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer sourceType;
    private Long sourceId;
    private Integer chunkNo;
    private String title;
    private String content;
    private String keywords;
    private Integer charLen;
    private Integer status;
    private LocalDateTime createTime;
}
