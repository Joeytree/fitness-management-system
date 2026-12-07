package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * coach_posture 表实体：动作姿势点评
 */
@Data
@TableName("coach_posture")
public class CoachPosture {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long coachId;
    private Long studentId;
    /** 媒体类型 1图片/2视频 */
    private Integer mediaType;
    /** 媒体 URL 列表（逗号分隔，图≤9张/视频≤30秒） */
    private String mediaUrls;
    /** 学员描述 */
    private String description;
    /** 教练点评文字 */
    private String reply;
    /** 教练附图（可选） */
    private String replyImage;
    private LocalDateTime replyTime;
    private LocalDateTime createTime;

}
