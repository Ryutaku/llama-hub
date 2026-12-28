package com.llama.hub.controller;

import com.github.pagehelper.PageHelper;
import com.llama.hub.mapper.AuditLogMapper;
import com.llama.hub.mapper.CallLogMapper;
import com.llama.hub.model.CallLog;
import com.llama.hub.model.PageResult;
import com.llama.hub.service.AuditService;
import com.llama.hub.service.KeyService;
import com.llama.hub.service.SettingService;
import com.llama.hub.service.StatsService;
import com.llama.hub.service.UpstreamHealthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 「详细记录问答」开关对日志接口下发的契约：关闭时剥离问答与请求/响应体，开启时原样返回 */
class AdminControllerLogDetailTest {

    private final CallLogMapper callLogMapper = mock(CallLogMapper.class);
    private final SettingService settingService = mock(SettingService.class);
    private final AdminController controller = new AdminController(
            mock(KeyService.class), mock(StatsService.class), mock(UpstreamHealthService.class),
            mock(AuditService.class), callLogMapper, mock(AuditLogMapper.class), settingService);

    @AfterEach
    void clearPage() {
        PageHelper.clearPage();
    }

    private CallLog rowWithContent() {
        CallLog log = new CallLog();
        log.setQuestion("提问");
        log.setAnswer("回答");
        log.setRequestBody("{\"model\":\"qwen3\"}");
        log.setResponseBody("{\"choices\":[]}");
        return log;
    }

    @Test
    void stripsContentFieldsWhenDetailDisabled() {
        when(settingService.isLogDetailEnabled()).thenReturn(false);
        when(callLogMapper.selectList(any(), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(rowWithContent())));

        PageResult<CallLog> result = controller.logs(null, null, null, null, 1, 50);

        CallLog row = result.getContent().get(0);
        assertNull(row.getQuestion());
        assertNull(row.getAnswer());
        assertNull(row.getRequestBody());
        assertNull(row.getResponseBody());
    }

    @Test
    void keepsContentFieldsWhenDetailEnabled() {
        when(settingService.isLogDetailEnabled()).thenReturn(true);
        when(callLogMapper.selectList(any(), any(), any(), any()))
                .thenReturn(new ArrayList<>(List.of(rowWithContent())));

        PageResult<CallLog> result = controller.logs(null, null, null, null, 1, 50);

        CallLog row = result.getContent().get(0);
        assertEquals("提问", row.getQuestion());
        assertEquals("回答", row.getAnswer());
        assertEquals("{\"model\":\"qwen3\"}", row.getRequestBody());
        assertEquals("{\"choices\":[]}", row.getResponseBody());
    }
}
