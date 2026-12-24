package com.llama.hub.model;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 路由配置整体视图：默认上游（表内第一行）+ 可视化维护的路由列表 */
@Data
public class ModelRoutesInfo {
    private String defaultUpstream;
    private String defaultApiKeyMasked;
    private LocalDateTime defaultUpdatedAt;
    private List<ModelRouteInfo> routes;
}
