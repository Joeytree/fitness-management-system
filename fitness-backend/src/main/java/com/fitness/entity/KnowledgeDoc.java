package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 知识文档（md/txt/csv 解析后切分入库）
 */
@Data
@TableName("knowledge_doc")
public class KnowledgeDoc {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String category;
    private String fileUrl;
    private String fileType;
    private Integer fileSize;
    private String contentText;
    private Integer chunkCount;
    /** 0草稿/1待审/2已发布/3已下架 */
    private Integer status;
    private Long ownerId;
    private LocalDate reviewDue;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
