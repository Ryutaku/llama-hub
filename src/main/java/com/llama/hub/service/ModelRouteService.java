package com.llama.hub.service;

import com.llama.hub.config.GatewayProperties;
import com.llama.hub.config.SchemaInitializer;
import com.llama.hub.mapper.DefaultUpstreamMapper;
import com.llama.hub.mapper.ModelRouteMapper;
import com.llama.hub.model.DefaultUpstream;
import com.llama.hub.model.DefaultUpstreamInfo;
import com.llama.hub.model.ModelRoute;
import com.llama.hub.model.ModelRouteInfo;
import com.llama.hub.model.ModelRoutesInfo;
import com.llama.hub.model.RouteTestResult;
import com.llama.hub.model.UpstreamStatusInfo;
import com.llama.hub.service.UpstreamRouter.RouteSource;
import com.llama.hub.service.UpstreamRouter.Upstream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 模型路由维护：以 H2 表 t_model_route（路由）+ t_gateway_default_upstream（默认上游）为唯一事实源；
 * 配置文件 gateway.upstream / gateway.model-routes 仅在启动时对应表为空作为种子导入一次。
 * 每次增删改落库后重建 UpstreamRouter 快照，即时生效。
 */
@Service
@Slf4j
public class ModelRouteService {

    private static final Long DEFAULT_UPSTREAM_ROW_ID = 1L;
    private static final String MODELS_SEPARATOR = ",";
    private static final int MODEL_NAME_MAX_LEN = 100;
    private static final int MODELS_JOINED_MAX_LEN = 1024;
    private static final int UPSTREAM_MAX_LEN = 256;
    private static final int API_KEY_MAX_LEN = 256;
    private static final int REMARK_MAX_LEN = 256;
    private static final int MASK_HEAD = 4;
    private static final int MASK_TAIL = 4;
    private static final int MASK_MIN_FULL_LEN = MASK_HEAD + MASK_TAIL + 2;

    private final ModelRouteMapper modelRouteMapper;
    private final DefaultUpstreamMapper defaultUpstreamMapper;
    private final UpstreamRouter upstreamRouter;
    private final GatewayProperties gatewayProperties;
    private final UpstreamHealthService upstreamHealthService;

    /** schemaInitializer 参数只为保证建表先于本服务的种子装载执行 */
    public ModelRouteService(ModelRouteMapper modelRouteMapper, DefaultUpstreamMapper defaultUpstreamMapper,
                             UpstreamRouter upstreamRouter, GatewayProperties gatewayProperties,
                             UpstreamHealthService upstreamHealthService, SchemaInitializer schemaInitializer) {
        this.modelRouteMapper = modelRouteMapper;
        this.defaultUpstreamMapper = defaultUpstreamMapper;
        this.upstreamRouter = upstreamRouter;
        this.gatewayProperties = gatewayProperties;
        this.upstreamHealthService = upstreamHealthService;
    }

    @PostConstruct
    public void init() {
        if (defaultUpstreamMapper.findById(DEFAULT_UPSTREAM_ROW_ID) == null) {
            seedDefaultUpstream();
        }
        if (modelRouteMapper.count() == 0) {
            seedFromProperties();
        }
        reloadRouter();
    }

    private void seedDefaultUpstream() {
        DefaultUpstream row = new DefaultUpstream();
        row.setId(DEFAULT_UPSTREAM_ROW_ID);
        row.setUpstream(parseUpstream(gatewayProperties.getUpstream()));
        row.setUpstreamApiKey(parseApiKey(gatewayProperties.getUpstreamApiKey()));
        row.setUpdatedAt(LocalDateTime.now());
        defaultUpstreamMapper.insert(row);
        log.info("Seeded default upstream from gateway.upstream into t_gateway_default_upstream: {}", row.getUpstream());
    }

    // ---------- 查询 ----------

    public ModelRoutesInfo list() {
        DefaultUpstream defaultRow = defaultRow();
        ModelRoutesInfo info = new ModelRoutesInfo();
        info.setDefaultUpstream(defaultRow.getUpstream());
        info.setDefaultApiKeyMasked(maskApiKey(defaultRow.getUpstreamApiKey()));
        info.setDefaultUpdatedAt(defaultRow.getUpdatedAt());
        info.setRoutes(modelRouteMapper.findAll().stream().map(this::toInfo).toList());
        return info;
    }

    // ---------- 增删改（调用方负责写审计日志） ----------

    /** 修改默认上游：upstream 必填；upstreamApiKey 字段缺失保持原 Key，显式传空清除 */
    public DefaultUpstreamInfo updateDefaultUpstream(Map<String, Object> body) {
        DefaultUpstream existing = defaultRow();
        String upstream = parseUpstream(body.get("upstream"));
        String apiKey = body.containsKey("upstreamApiKey")
                ? parseApiKey(body.get("upstreamApiKey"))
                : existing.getUpstreamApiKey();
        DefaultUpstream updated = new DefaultUpstream();
        updated.setId(DEFAULT_UPSTREAM_ROW_ID);
        updated.setUpstream(upstream);
        updated.setUpstreamApiKey(apiKey);
        updated.setUpdatedAt(LocalDateTime.now());
        defaultUpstreamMapper.update(updated);
        reloadRouter();
        log.info("Default upstream updated: upstream={}", upstream);
        DefaultUpstreamInfo info = new DefaultUpstreamInfo();
        info.setUpstream(upstream);
        info.setApiKeyMasked(maskApiKey(apiKey));
        return info;
    }

    public ModelRouteInfo create(Map<String, Object> body) {
        List<String> models = parseModels(body.get("models"));
        String upstream = parseUpstream(body.get("upstream"));
        String apiKey = parseApiKey(body.get("upstreamApiKey"));
        String remark = parseRemark(body.get("remark"));
        checkModelConflicts(models, null);
        ModelRoute route = new ModelRoute();
        route.setModels(joinModels(models));
        route.setUpstream(upstream);
        route.setUpstreamApiKey(apiKey);
        route.setRemark(remark);
        route.setCreatedAt(LocalDateTime.now());
        route.setUpdatedAt(LocalDateTime.now());
        modelRouteMapper.insert(route);
        reloadRouter();
        log.info("Model route created: id={} models={} upstream={}", route.getId(), route.getModels(), upstream);
        return toInfo(route);
    }

    public ModelRouteInfo update(Long id, Map<String, Object> body) {
        ModelRoute existing = requireById(id);
        List<String> models = parseModels(body.get("models"));
        String upstream = parseUpstream(body.get("upstream"));
        String remark = parseRemark(body.get("remark"));
        // 上游 Key：字段缺失 = 保持原值；显式传空 = 清除
        String apiKey = body.containsKey("upstreamApiKey")
                ? parseApiKey(body.get("upstreamApiKey"))
                : existing.getUpstreamApiKey();
        checkModelConflicts(models, id);
        existing.setModels(joinModels(models));
        existing.setUpstream(upstream);
        existing.setUpstreamApiKey(apiKey);
        existing.setRemark(remark);
        existing.setUpdatedAt(LocalDateTime.now());
        modelRouteMapper.update(existing);
        reloadRouter();
        log.info("Model route updated: id={} models={} upstream={}", id, existing.getModels(), upstream);
        return toInfo(existing);
    }

    /** 删除并返回被删的行，供调用方写审计 */
    public ModelRoute delete(Long id) {
        ModelRoute existing = requireById(id);
        modelRouteMapper.deleteById(id);
        reloadRouter();
        log.info("Model route deleted: id={} models={} upstream={}", id, existing.getModels(), existing.getUpstream());
        return existing;
    }

    /** 立即探活该路由的上游（携带其 API Key），并刷新周期探测缓存 */
    public RouteTestResult test(Long id) {
        ModelRoute route = requireById(id);
        return toTestResult(upstreamHealthService.probe(
                new Upstream(route.getUpstream(), route.getUpstreamApiKey())));
    }

    /** 立即探活默认上游 */
    public RouteTestResult testDefaultUpstream() {
        DefaultUpstream row = defaultRow();
        return toTestResult(upstreamHealthService.probe(
                new Upstream(row.getUpstream(), row.getUpstreamApiKey())));
    }

    private RouteTestResult toTestResult(UpstreamStatusInfo probe) {
        RouteTestResult result = new RouteTestResult();
        result.setOk(probe.isUp());
        result.setLatencyMs(probe.getLatencyMs());
        result.setMessage(probe.getMessage());
        return result;
    }

    // ---------- 内部 ----------

    private void seedFromProperties() {
        List<GatewayProperties.ModelRoute> configured = gatewayProperties.getModelRoutes();
        for (GatewayProperties.ModelRoute route : configured) {
            ModelRoute row = new ModelRoute();
            row.setModels(joinModels(parseModels(route.getModels())));
            row.setUpstream(parseUpstream(route.getUpstream()));
            row.setUpstreamApiKey(trimToNull(route.getUpstreamApiKey()));
            row.setRemark(null);
            row.setCreatedAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            modelRouteMapper.insert(row);
        }
        if (!configured.isEmpty()) {
            log.info("Seeded {} model route(s) from gateway.model-routes into t_model_route", configured.size());
        }
    }

    private void reloadRouter() {
        DefaultUpstream defaultRow = defaultRow();
        Upstream defaultUpstream = new Upstream(defaultRow.getUpstream(), defaultRow.getUpstreamApiKey());
        List<RouteSource> sources = modelRouteMapper.findAll().stream()
                .map(row -> new RouteSource(splitModels(row.getModels()), row.getUpstream(), row.getUpstreamApiKey()))
                .toList();
        upstreamRouter.reload(defaultUpstream, sources);
    }

    /** 默认上游行；正常情况下启动种子后必存在，缺失时兜底读配置文件 */
    private DefaultUpstream defaultRow() {
        DefaultUpstream row = defaultUpstreamMapper.findById(DEFAULT_UPSTREAM_ROW_ID);
        if (row == null) {
            row = new DefaultUpstream();
            row.setId(DEFAULT_UPSTREAM_ROW_ID);
            row.setUpstream(gatewayProperties.getUpstream());
            row.setUpstreamApiKey(gatewayProperties.getUpstreamApiKey());
        }
        return row;
    }

    private ModelRoute requireById(Long id) {
        ModelRoute route = modelRouteMapper.findById(id);
        if (route == null) {
            throw new ApiException(404, "路由不存在: id=" + id);
        }
        return route;
    }

    private ModelRouteInfo toInfo(ModelRoute route) {
        ModelRouteInfo info = new ModelRouteInfo();
        info.setId(route.getId());
        info.setModels(splitModels(route.getModels()));
        info.setUpstream(route.getUpstream());
        info.setApiKeyMasked(maskApiKey(route.getUpstreamApiKey()));
        info.setRemark(route.getRemark());
        info.setCreatedAt(route.getCreatedAt());
        info.setUpdatedAt(route.getUpdatedAt());
        return info;
    }

    // ---------- 参数解析与校验 ----------

    /** 接受 List<String> 或逗号分隔字符串；trim、去空、去重（保持顺序） */
    private List<String> parseModels(Object raw) {
        List<String> tokens = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                tokens.add(item == null ? "" : String.valueOf(item));
            }
        } else if (raw != null) {
            tokens.add(String.valueOf(raw));
        }
        Set<String> models = new LinkedHashSet<>();
        for (String token : tokens) {
            for (String piece : token.split(MODELS_SEPARATOR)) {
                String model = piece.trim();
                if (model.isEmpty()) {
                    continue;
                }
                if (model.length() > MODEL_NAME_MAX_LEN) {
                    throw new IllegalArgumentException("模型名过长（最多 " + MODEL_NAME_MAX_LEN + " 字符）: " + model);
                }
                models.add(model);
            }
        }
        if (models.isEmpty()) {
            throw new IllegalArgumentException("请至少提供一个模型名");
        }
        List<String> result = new ArrayList<>(models);
        if (joinModels(result).length() > MODELS_JOINED_MAX_LEN) {
            throw new IllegalArgumentException("模型名列表过长（合计最多 " + MODELS_JOINED_MAX_LEN + " 字符）");
        }
        return result;
    }

    private String parseUpstream(Object raw) {
        String upstream = trimToNull(raw == null ? null : String.valueOf(raw));
        if (upstream == null) {
            throw new IllegalArgumentException("上游地址不能为空");
        }
        if (upstream.length() > UPSTREAM_MAX_LEN) {
            throw new IllegalArgumentException("上游地址过长（最多 " + UPSTREAM_MAX_LEN + " 字符）");
        }
        URI uri;
        try {
            uri = URI.create(upstream);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("上游地址格式不合法: " + upstream);
        }
        boolean schemeOk = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        if (!schemeOk || uri.getHost() == null) {
            throw new IllegalArgumentException("上游地址必须以 http:// 或 https:// 开头且包含主机名: " + upstream);
        }
        return upstream;
    }

    private String parseApiKey(Object raw) {
        String key = trimToNull(raw == null ? null : String.valueOf(raw));
        if (key != null && key.length() > API_KEY_MAX_LEN) {
            throw new IllegalArgumentException("上游 Key 过长（最多 " + API_KEY_MAX_LEN + " 字符）");
        }
        return key;
    }

    private String parseRemark(Object raw) {
        String remark = trimToNull(raw == null ? null : String.valueOf(raw));
        if (remark != null && remark.length() > REMARK_MAX_LEN) {
            throw new IllegalArgumentException("备注过长（最多 " + REMARK_MAX_LEN + " 字符）");
        }
        return remark;
    }

    /** 同一模型只允许属于一条路由（与 UpstreamRouter 的构造期校验同规则，提前给管理端报友好错误） */
    private void checkModelConflicts(List<String> models, Long selfId) {
        Map<String, Long> owner = new HashMap<>();
        for (ModelRoute row : modelRouteMapper.findAll()) {
            if (row.getId().equals(selfId)) {
                continue;
            }
            for (String model : splitModels(row.getModels())) {
                owner.put(model, row.getId());
            }
        }
        List<String> conflicts = models.stream().filter(owner::containsKey).toList();
        if (!conflicts.isEmpty()) {
            throw new IllegalArgumentException("模型已被其它路由占用: " + String.join(MODELS_SEPARATOR, conflicts));
        }
    }

    private List<String> splitModels(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String piece : csv.split(MODELS_SEPARATOR)) {
            String model = piece.trim();
            if (!model.isEmpty()) {
                result.add(model);
            }
        }
        return result;
    }

    private String joinModels(List<String> models) {
        return String.join(MODELS_SEPARATOR, models);
    }

    private String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** 上游 Key 掩码：保留头尾各 4 位，短 Key 只留首字符，空返回 null */
    public static String maskApiKey(String key) {
        String k = key == null ? null : key.trim();
        if (k == null || k.isEmpty()) {
            return null;
        }
        if (k.length() < MASK_MIN_FULL_LEN) {
            return k.charAt(0) + "…";
        }
        return k.substring(0, MASK_HEAD) + "…" + k.substring(k.length() - MASK_TAIL);
    }
}
