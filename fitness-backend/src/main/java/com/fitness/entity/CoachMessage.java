package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * coach_message 表实体：教练-学员异步消息
 */
@Data
@TableName("coach_message")
public class CoachMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long coachId;
    private Long studentId;
    /** 发送方 1教练/2学员 */
    private Integer senderType;
    private String content;
    /** 可选图片 URL */
    private String image;
    /** 0未读/1已读 */
    private Integer readFlag;
    /** 1聊天 2系统 3预约 */
    private Integer msgType;
    private LocalDateTime createTime;

}
