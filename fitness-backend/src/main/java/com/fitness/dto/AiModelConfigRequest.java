package com.fitness.dto;

import lombok.Data;

/**
 * 模型配置的创建/更新入参。更新时 apiKey 留空表示不修改。
 */
@Data
public class AiModelConfigRequest {
    private String name;
    private String provider;
    private String baseUrl;
    private String model;
    private String apiKey;
    private Double temperature;
    private Integer maxTokens;
    private Integer status;
    private String remark;
    private String extraHeaders;
}
