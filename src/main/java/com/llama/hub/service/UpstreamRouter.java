package com.llama.hub.service;

import com.llama.hub.config.GatewayProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模型 → 上游路由表。
 * 路由数据以 H2 表 t_model_route 与 t_gateway_default_upstream 为准（ModelRouteService 维护），
 * 本类只持有不可变快照；增删改后整体原子替换快照，转发路径每次请求无锁读，变更即时生效，进行中的请求不受影响。
 */
@Component
public class UpstreamRouter {

    private volatile Snapshot snapshot;

    public UpstreamRouter(GatewayProperties properties) {
        Upstream initialDefault = new Upstream(properties.getUpstream(), properties.getUpstreamApiKey());
        List<RouteSource> initial = properties.getModelRoutes().stream()
                .map(route -> new RouteSource(route.getModels(), route.getUpstream(), route.getUpstreamApiKey()))
                .toList();
        snapshot = buildSnapshot(initialDefault, initial);
    }

    /** 以库表全量内容重建快照（启动装载与管理端增删改后调用） */
    public synchronized void reload(Upstream defaultUpstream, List<RouteSource> routes) {
        snapshot = buildSnapshot(defaultUpstream, routes);
    }

    public Upstream defaultUpstream() {
        return snapshot.defaultUpstream();
    }

    public Upstream resolve(String model) {
        Snapshot current = snapshot;
        // 不可变 Map 不允许 null 键查询（GET /v1/models 等请求解析不出 model），空值直接走默认上游
        if (model == null) {
            return current.defaultUpstream();
        }
        return current.modelRoutes().getOrDefault(model, current.defaultUpstream());
    }

    public List<Upstream> upstreams() {
        return snapshot.upstreams();
    }

    private Snapshot buildSnapshot(Upstream defaultUpstream, List<RouteSource> routes) {
        Map<String, Upstream> modelRoutes = new HashMap<>();
        List<Upstream> configured = new ArrayList<>();
        configured.add(defaultUpstream);
        for (RouteSource route : routes) {
            if (route.models().isEmpty() || route.upstream() == null || route.upstream().isBlank()) {
                throw new IllegalArgumentException("Each model route requires models and an upstream");
            }
            Upstream upstream = new Upstream(route.upstream(), route.apiKey());
            for (String model : route.models()) {
                if (model.isBlank() || modelRoutes.putIfAbsent(model, upstream) != null) {
                    throw new IllegalArgumentException("Blank or duplicate model in model routes: " + model);
                }
            }
            configured.add(upstream);
        }
        return new Snapshot(defaultUpstream, Map.copyOf(modelRoutes), configured.stream().distinct().toList());
    }

    /** 重建快照的输入：模型名列表 + 上游地址 + 上游 Key */
    public record RouteSource(List<String> models, String upstream, String apiKey) {
    }

    private record Snapshot(Upstream defaultUpstream, Map<String, Upstream> modelRoutes, List<Upstream> upstreams) {
    }

    public record Upstream(String url, String apiKey) {
        public Upstream {
            url = url.replaceFirst("/+$", "");
        }

        public void authorize(HttpHeaders headers) {
            if (apiKey != null && !apiKey.isBlank()) {
                headers.setBearerAuth(apiKey);
            }
        }
    }
}
