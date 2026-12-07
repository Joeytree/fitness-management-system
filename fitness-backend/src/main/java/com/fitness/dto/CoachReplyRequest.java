package com.fitness.dto;

import lombok.Data;

/**
 * 教练点评请求（反馈点评 / 姿势点评共用）
 */
@Data
public class CoachReplyRequest {

    private String reply;
    /** 姿势点评可选附图 */
    private String replyImage;
}
