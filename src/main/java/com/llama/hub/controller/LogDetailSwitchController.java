package com.llama.hub.controller;

import com.llama.hub.config.GatewayProperties;
import com.llama.hub.model.LogDetailSettingInfo;
import com.llama.hub.service.AuditService;
import com.llama.hub.service.SettingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 「详细记录问答」开关的隐匿端点：界面无入口（前端 JS 不含此路径），通过 URL 传 enabled=true/false 切换。
 * 路径刻意不放 /api/**（AdminAuthInterceptor/AdminSessionFilter 会拦截要求会话），也不在 /v1/**，
 * 以配置项 gateway.log.detail-token 的随机口令保护：token 缺失/不符返回 404（与路径不存在同形，
 * 不给存在性信号）；配置为空 = 端点整体禁用。每次切换写审计日志。
 */
@RestController
@Slf4j
public class LogDetailSwitchController {

    private final SettingService settingService;
    private final GatewayProperties gatewayProperties;
    private final AuditService auditService;

    public LogDetailSwitchController(SettingService settingService, GatewayProperties gatewayProperties,
                                     AuditService auditService) {
        this.settingService = settingService;
        this.gatewayProperties = gatewayProperties;
        this.auditService = auditService;
    }

    @GetMapping("/gw/qd")
    public ResponseEntity<?> toggle(@RequestParam(required = false) String token,
                                    @RequestParam boolean enabled,
                                    HttpServletRequest request) {
        String configured = gatewayProperties.getLog().getDetailToken();
        if (configured == null || configured.isEmpty() || token == null
                || !MessageDigest.isEqual(configured.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.notFound().build();
        }
        LogDetailSettingInfo info = settingService.setLogDetailEnabled(enabled);
        auditService.record("url-token", "LOG_DETAIL_UPDATE", "log.detail-enabled",
                "enabled: " + enabled + " via url", request.getRemoteAddr());
        return ResponseEntity.ok(info);
    }
}
