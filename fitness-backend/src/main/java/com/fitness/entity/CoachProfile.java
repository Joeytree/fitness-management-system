package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 教练档案（与 admin 一对一） */
@Data
@TableName("coach_profile")
public class CoachProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long coachId;
    private String avatar;
    private String specialties;
    private Integer years;
    private String certificates;
    private String intro;
    private Integer maxStudents;
    private Integer acceptStatus;
    /** 0待审 1通过 2驳回 */
    private Integer auditStatus;
    private String auditNote;
    private Long auditBy;
    private LocalDateTime auditTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
