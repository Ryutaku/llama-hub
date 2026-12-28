package com.llama.hub.controller;

import com.llama.hub.config.GatewayProperties;
import com.llama.hub.model.LogDetailSettingInfo;
import com.llama.hub.service.AuditService;
import com.llama.hub.service.SettingService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 隐匿开关端点契约：token 不符/未配置一律 404（与路径不存在同形），token 匹配才切换并写审计 */
class LogDetailSwitchControllerTest {

    private final SettingService settingService = mock(SettingService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final GatewayProperties gatewayProperties = new GatewayProperties();
    private final LogDetailSwitchController controller =
            new LogDetailSwitchController(settingService, gatewayProperties, auditService);
    private final HttpServletRequest request = mock(HttpServletRequest.class);

    private void setConfiguredToken(String token) {
        gatewayProperties.getLog().setDetailToken(token);
    }

    @Test
    void rejectsWhenTokenNotConfigured() {
        setConfiguredToken("");
        ResponseEntity<?> resp = controller.toggle("any", true, request);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        verify(settingService, never()).setLogDetailEnabled(anyBoolean());
    }

    @Test
    void rejectsWhenTokenMissing() {
        setConfiguredToken("s3cr3t");
        ResponseEntity<?> resp = controller.toggle(null, true, request);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
    }

    @Test
    void rejectsWhenTokenMismatch() {
        setConfiguredToken("s3cr3t");
        ResponseEntity<?> resp = controller.toggle("guess", false, request);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        verify(settingService, never()).setLogDetailEnabled(anyBoolean());
        verify(auditService, never()).record(anyString(), anyString(), anyString(), anyString(), any());
    }

    @Test
    void togglesOnAndAuditsWhenTokenMatches() {
        setConfiguredToken("s3cr3t");
        when(request.getRemoteAddr()).thenReturn("10.0.0.1");
        when(settingService.setLogDetailEnabled(true))
                .thenReturn(new LogDetailSettingInfo(true, LocalDateTime.now()));

        ResponseEntity<?> resp = controller.toggle("s3cr3t", true, request);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        verify(settingService).setLogDetailEnabled(true);
        verify(auditService).record(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void togglesOffWhenTokenMatches() {
        setConfiguredToken("s3cr3t");
        when(settingService.setLogDetailEnabled(false))
                .thenReturn(new LogDetailSettingInfo(false, LocalDateTime.now()));

        ResponseEntity<?> resp = controller.toggle("s3cr3t", false, request);

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        verify(settingService).setLogDetailEnabled(false);
    }
}
