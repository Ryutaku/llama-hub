package com.llama.hub.controller;

import com.llama.hub.model.DefaultUpstreamInfo;
import com.llama.hub.model.ModelRoute;
import com.llama.hub.model.ModelRouteInfo;
import com.llama.hub.model.ModelRoutesInfo;
import com.llama.hub.model.RouteTestResult;
import com.llama.hub.service.AuditService;
import com.llama.hub.service.ModelRouteService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 模型路由管理端接口：增删改落库后即时重建转发快照，无需重启网关。
 * 受 AdminSessionFilter（会话）与 IpWhitelistFilter（IP 白名单）保护，敏感操作全部写审计日志。
 */
@RestController
public class ModelRouteController {

    private final ModelRouteService modelRouteService;
    private final AuditService auditService;

    public ModelRouteController(ModelRouteService modelRouteService, AuditService auditService) {
        this.modelRouteService = modelRouteService;
        this.auditService = auditService;
    }

    @GetMapping("/api/admin/routes")
    public ModelRoutesInfo listRoutes() {
        return modelRouteService.list();
    }

    @PostMapping("/api/admin/routes")
    public ModelRouteInfo createRoute(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ModelRouteInfo created = modelRouteService.create(body);
        auditService.record(username(request), "ROUTE_CREATE", String.join(",", created.getModels()),
                "upstream: " + created.getUpstream(), request.getRemoteAddr());
        return created;
    }

    @PutMapping("/api/admin/default-upstream")
    public DefaultUpstreamInfo updateDefaultUpstream(@RequestBody Map<String, Object> body,
                                                     HttpServletRequest request) {
        DefaultUpstreamInfo updated = modelRouteService.updateDefaultUpstream(body);
        auditService.record(username(request), "DEFAULT_UPSTREAM_UPDATE", updated.getUpstream(),
                "apiKey: " + (updated.getApiKeyMasked() == null ? "none" : updated.getApiKeyMasked()),
                request.getRemoteAddr());
        return updated;
    }

    @PostMapping("/api/admin/default-upstream/test")
    public RouteTestResult testDefaultUpstream(HttpServletRequest request) {
        RouteTestResult result = modelRouteService.testDefaultUpstream();
        auditService.record(username(request), "DEFAULT_UPSTREAM_TEST", "default-upstream",
                "ok: " + result.isOk() + "; " + result.getMessage(), request.getRemoteAddr());
        return result;
    }

    @PutMapping("/api/admin/routes/{id}")
    public ModelRouteInfo updateRoute(@PathVariable Long id, @RequestBody Map<String, Object> body,
                                      HttpServletRequest request) {
        ModelRouteInfo updated = modelRouteService.update(id, body);
        auditService.record(username(request), "ROUTE_UPDATE", String.join(",", updated.getModels()),
                "id: " + id + "; upstream: " + updated.getUpstream(), request.getRemoteAddr());
        return updated;
    }

    @DeleteMapping("/api/admin/routes/{id}")
    public ResponseEntity<Void> deleteRoute(@PathVariable Long id, HttpServletRequest request) {
        ModelRoute deleted = modelRouteService.delete(id);
        auditService.record(username(request), "ROUTE_DELETE", deleted.getModels(),
                "id: " + id + "; upstream: " + deleted.getUpstream(), request.getRemoteAddr());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/admin/routes/{id}/test")
    public RouteTestResult testRoute(@PathVariable Long id, HttpServletRequest request) {
        RouteTestResult result = modelRouteService.test(id);
        auditService.record(username(request), "ROUTE_TEST", String.valueOf(id),
                "ok: " + result.isOk() + "; " + result.getMessage(), request.getRemoteAddr());
        return result;
    }

    private String username(HttpServletRequest request) {
        Object u = request.getSession().getAttribute(AuthController.SESSION_USER);
        return u instanceof String ? (String) u : "unknown";
    }
}
