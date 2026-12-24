package com.llama.hub.model;

import lombok.Data;

import java.time.LocalDateTime;

/** 模型路由行（t_model_route）：models 以逗号分隔存多个模型名 */
@Data
public class ModelRoute {
    private Long id;
    private String models;
    private String upstream;
    private String upstreamApiKey;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
