package com.llama.hub.model;

import lombok.Data;

/** 路由连通测试结果（对上游探活） */
@Data
public class RouteTestResult {
    private boolean ok;
    private long latencyMs;
    private String message;
}
