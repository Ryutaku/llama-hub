package com.llama.hub.controller;

import com.llama.hub.config.AdminAuthInterceptor;
import com.llama.hub.config.MyBatisConfig;
import com.llama.hub.mapper.CallLogMapper;
import com.llama.hub.mapper.SchemaMapper;
import com.llama.hub.model.CallLog;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import com.llama.hub.service.ApiException;
import com.llama.hub.web.GlobalExceptionHandler;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CallLogSyncControllerTest {
    @Test
    void snapshotCursorOrdersByInsertIdAndExcludesBodies() throws Exception {
        var source = new DriverManagerDataSource("jdbc:h2:mem:sync-test;DB_CLOSE_DELAY=-1", "sa", "");
        try (SqlSession session = new MyBatisConfig().sqlSessionFactory(source).openSession(true)) {
            session.getMapper(SchemaMapper.class).init();
            CallLogMapper mapper = session.getMapper(CallLogMapper.class);
            CallLog first = row(LocalDateTime.of(2026, 12, 8, 10, 0), 200);
            mapper.insert(first);
            CallLog late = row(first.getStartedAt().minusHours(1), 502);
            mapper.insert(late);
            var controller = new CallLogSyncController(mapper);
            var page = controller.sync(0, null, 1);
            assertEquals(first.getId(), page.content().getFirst().getId());
            assertEquals(late.getId(), page.untilId());
            assertTrue(page.hasMore());
            mapper.insert(row(first.getStartedAt().plusHours(1), 200));
            var next = controller.sync(page.nextId(), page.untilId(), 1);
            assertEquals(late.getId(), next.content().getFirst().getId());
            assertEquals(502, next.content().getFirst().getStatusCode());
            assertFalse(next.hasMore());
            String json = new tools.jackson.databind.ObjectMapper().writeValueAsString(next);
            assertFalse(json.contains("requestBody"));
            assertFalse(json.contains("private-body"));
            assertThrows(ApiException.class, () -> controller.sync(-1, null, 1));
            assertThrows(ApiException.class, () -> controller.sync(0, null, 1001));
            assertThrows(ApiException.class, () -> controller.sync(100, null, 10));
        }
    }

    @Test
    void httpValidationKeepsCorrectStatusWithGlobalExceptionHandler() throws Exception {
        var mapper = mock(CallLogMapper.class);
        when(mapper.findMaxId()).thenReturn(0L);
        var mvc = MockMvcBuilders.standaloneSetup(new CallLogSyncController(mapper))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/api/admin/logs/sync").param("size", "1001")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/logs/sync").param("afterId", "10")).andExpect(status().isConflict());
        mvc.perform(get("/api/admin/logs/sync")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void syncEndpointStillRequiresAdminSessionAndAllowedIp() throws Exception {
        var interceptor = new AdminAuthInterceptor("127.0.0.1");
        var request = new MockHttpServletRequest("GET", "/api/admin/logs/sync");
        request.setRemoteAddr("127.0.0.1");
        var response = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(401, response.getStatus());
        request.getSession().setAttribute(AuthController.SESSION_USER, "admin");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        request.setRemoteAddr("10.0.0.2");
        response = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(request, response, new Object()));
        assertEquals(403, response.getStatus());
    }

    private CallLog row(LocalDateTime startedAt, int status) {
        CallLog row = new CallLog();
        row.setKeyId(1L);
        row.setRequestId(java.util.UUID.randomUUID().toString());
        row.setKeyName("test-key");
        row.setModel("qwen3");
        row.setPromptTokens(1000);
        row.setCachedTokens(800);
        row.setCompletionTokens(100);
        row.setTotalTokens(1100);
        row.setStatusCode(status);
        row.setStartedAt(startedAt);
        row.setRequestBody("private-body");
        return row;
    }
}
