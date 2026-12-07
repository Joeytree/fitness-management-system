package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * coach_student 表实体：教练-学员绑定关系
 */
@Data
@TableName("coach_student")
public class CoachStudent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long coachId;
    private Long studentId;
    /** 教练自定义分组标签 */
    private String groupName;
    /** 绑定状态 0待确认（邀请）/1已绑定 */
    private Integer status;
    private LocalDateTime createTime;

    /** 1教练邀请 2学员申请 3超管指派 */
    private Integer initiator;
    /** 申请诉求 / 指派备注 */
    private String applyNote;
    private LocalDateTime handleTime;

}
