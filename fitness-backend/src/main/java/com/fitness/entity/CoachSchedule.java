package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 教练可约时段 */
@Data
@TableName("coach_schedule")
public class CoachSchedule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long coachId;
    private LocalDate scheduleDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer capacity;
    private Integer booked;
    /** 0可约 1已满 2已关闭 */
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
}
