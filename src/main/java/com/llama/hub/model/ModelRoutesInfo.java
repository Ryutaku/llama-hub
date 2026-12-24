package com.llama.hub.model;

import lombok.Data;

import java.util.List;

/** 路由配置整体视图：默认上游（只读，来自配置文件）+ 可视化维护的路由列表 */
@Data
public class ModelRoutesInfo {
    private String defaultUpstream;
    private String defaultApiKeyMasked;
    private List<ModelRouteInfo> routes;
}
