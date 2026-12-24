package com.llama.hub.service;

import lombok.extern.slf4j.Slf4j;
import com.llama.hub.model.UpstreamStatusInfo;
import com.llama.hub.model.UpstreamHealthInfo;
import com.llama.hub.service.UpstreamRouter.Upstream;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 对路由表中出现的全部上游实例做周期探活（默认上游 + 各路由上游）。
 * /health 不通时回落 GET /v1/models（兼容受 API Key 保护的 llama.cpp 实例）。
 */
@Service
@Slf4j
public class UpstreamHealthService {

    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(2);
    private static final String[] PROBE_PATHS = {"/health", "/v1/models"};
    private static final int MESSAGE_MAX_LEN = 200;

    private final WebClient.Builder webClientBuilder;
    private final UpstreamRouter upstreamRouter;

    private final Map<Upstream, UpstreamStatusInfo> cache = new ConcurrentHashMap<>();

    public UpstreamHealthService(WebClient.Builder webClientBuilder, UpstreamRouter upstreamRouter) {
        this.webClientBuilder = webClientBuilder;
        this.upstreamRouter = upstreamRouter;
    }

    @PostConstruct
    public void init() {
        probeAll();
    }

    @Scheduled(fixedRate = 30000)
    public void probeAll() {
        List<Upstream> current = upstreamRouter.upstreams();
        for (Upstream upstream : current) {
            cache.put(upstream, probe(upstream));
        }
        // 路由删除后的上游移出缓存
        cache.keySet().retainAll(new HashSet<>(current));
    }

    /** 立即探测一个上游实例，返回状态（不落缓存）；up=false 表示两个探测端点都不可用 */
    public UpstreamStatusInfo probe(Upstream upstream) {
        long start = System.currentTimeMillis();
        UpstreamStatusInfo info = new UpstreamStatusInfo();
        String lastError = null;
        for (String path : PROBE_PATHS) {
            try {
                Integer code = webClientBuilder.clone()
                        .baseUrl(upstream.url())
                        .build()
                        .get().uri(path)
                        .headers(headers -> upstream.authorize(headers))
                        .exchangeToMono(resp -> resp.releaseBody().thenReturn(resp.statusCode().value()))
                        .timeout(PROBE_TIMEOUT)
                        .block();
                if (code != null && code < 400) {
                    info.setUp(true);
                    info.setLatencyMs(System.currentTimeMillis() - start);
                    info.setLastCheckedAt(System.currentTimeMillis());
                    info.setMessage(path + " HTTP " + code);
                    return info;
                }
                lastError = path + " HTTP " + code;
            } catch (Exception e) {
                lastError = path + " " + briefError(e);
            }
        }
        info.setUp(false);
        info.setLatencyMs(-1);
        info.setLastCheckedAt(System.currentTimeMillis());
        info.setMessage(lastError == null ? "unreachable" : lastError);
        return info;
    }

    /** 默认上游状态（侧边栏与仪表盘的既有契约）；快照换了新上游时缓存未命中即当场探测一次 */
    public UpstreamStatusInfo status() {
        return cache.computeIfAbsent(upstreamRouter.defaultUpstream(), this::probe);
    }

    /** 全部上游实例的状态列表（路由页展示），顺序与 UpstreamRouter.upstreams() 一致 */
    public List<UpstreamHealthInfo> statuses() {
        Upstream defaultUpstream = upstreamRouter.defaultUpstream();
        List<UpstreamHealthInfo> out = new ArrayList<>();
        for (Upstream upstream : upstreamRouter.upstreams()) {
            UpstreamStatusInfo cached = cache.computeIfAbsent(upstream, this::probe);
            UpstreamHealthInfo info = new UpstreamHealthInfo();
            info.setUrl(upstream.url());
            info.setDefault(upstream.equals(defaultUpstream));
            info.setUp(cached.isUp());
            info.setLatencyMs(cached.getLatencyMs());
            info.setLastCheckedAt(cached.getLastCheckedAt());
            info.setMessage(cached.getMessage());
            out.add(info);
        }
        return out;
    }

    private String briefError(Exception e) {
        String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        msg = msg.replace('\n', ' ').replace('\r', ' ');
        return msg.length() > MESSAGE_MAX_LEN ? msg.substring(0, MESSAGE_MAX_LEN) : msg;
    }
}
