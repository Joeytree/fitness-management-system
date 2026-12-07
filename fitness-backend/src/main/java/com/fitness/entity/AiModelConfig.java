package com.fitness.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 模型配置（Key 加密存储，后台可切换多家国产模型）
 */
@Data
@TableName("ai_model_config")
public class AiModelConfig {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String provider;
    private String baseUrl;
    private String model;
    private String apiKeyCipher;
    private String apiKeyMask;
    private BigDecimal temperature;
    private Integer maxTokens;
    private String extraHeaders;
    private Integer isDefault;
    private Integer status;
    private Integer lastTestOk;
    private String lastTestMsg;
    private LocalDateTime lastTestTime;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
