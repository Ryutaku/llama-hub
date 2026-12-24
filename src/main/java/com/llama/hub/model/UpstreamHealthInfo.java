package com.llama.hub.model;

import lombok.Data;

/** 单个上游实例的健康状态（含地址，供路由页展示全部上游） */
@Data
public class UpstreamHealthInfo {
    private String url;
    private boolean isDefault;
    private boolean up;
    private long latencyMs;
    private Long lastCheckedAt;
    private String message;
}
