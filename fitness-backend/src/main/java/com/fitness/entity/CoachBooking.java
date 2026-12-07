package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约记录 */
@Data
@TableName("coach_booking")
public class CoachBooking {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long scheduleId;
    private Long coachId;
    private Long userId;
    /** 0待确认 1已确认 2已取消 3已完成 4爽约 */
    private Integer status;
    private String userNote;
    private String coachNote;
    private Integer rating;
    private String ratingNote;
    private LocalDateTime createTime;
    private LocalDateTime confirmTime;
    private LocalDateTime cancelTime;
}
