package com.llama.hub.model;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 单条模型路由的视图对象；上游 Key 只回显掩码，不回显明文 */
@Data
public class ModelRouteInfo {
    private Long id;
    private List<String> models;
    private String upstream;
    private String apiKeyMasked;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
