package com.llama.hub.service;

import com.llama.hub.config.GatewayProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class UpstreamRouter {

    private final Upstream defaultUpstream;
    private final Map<String, Upstream> modelRoutes = new HashMap<>();
    private final List<Upstream> upstreams;

    public UpstreamRouter(GatewayProperties properties) {
        defaultUpstream = new Upstream(properties.getUpstream(), properties.getUpstreamApiKey());
        List<Upstream> configuredUpstreams = new ArrayList<>();
        configuredUpstreams.add(defaultUpstream);
        for (GatewayProperties.ModelRoute route : properties.getModelRoutes()) {
            if (route.getModels().isEmpty() || route.getUpstream() == null || route.getUpstream().isBlank()) {
                throw new IllegalArgumentException("Each gateway.model-routes entry requires models and an upstream");
            }
            Upstream upstream = new Upstream(route.getUpstream(), route.getUpstreamApiKey());
            for (String model : route.getModels()) {
                if (model.isBlank() || modelRoutes.putIfAbsent(model, upstream) != null) {
                    throw new IllegalArgumentException("Blank or duplicate model in gateway.model-routes: " + model);
                }
            }
            configuredUpstreams.add(upstream);
        }
        upstreams = configuredUpstreams.stream().distinct().toList();
    }

    public Upstream resolve(String model) {
        return modelRoutes.getOrDefault(model, defaultUpstream);
    }

    public List<Upstream> upstreams() {
        return upstreams;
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
