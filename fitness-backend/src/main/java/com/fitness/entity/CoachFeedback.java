package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * coach_feedback 表实体：训练反馈与点评
 */
@Data
@TableName("coach_feedback")
public class CoachFeedback {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long coachId;
    private Long studentId;
    /** 关联训练记录（training_record.id，可空） */
    private Long recordId;
    /** 学员自评难度 1偏简单/2适中/3偏难 */
    private Integer difficulty;
    /** 学员反馈内容 */
    private String content;
    /** 教练点评 */
    private String reply;
    private LocalDateTime replyTime;
    private LocalDateTime createTime;

}
