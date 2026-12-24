package com.llama.hub.model;

import lombok.Data;

import java.time.LocalDateTime;

/** 默认上游行（t_gateway_default_upstream，单行固定 id=1）：未命中路由的模型都发往这里 */
@Data
public class DefaultUpstream {
    private Long id;
    private String upstream;
    private String upstreamApiKey;
    private LocalDateTime updatedAt;
}
