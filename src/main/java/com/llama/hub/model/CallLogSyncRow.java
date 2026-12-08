package com.llama.hub.model;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 提供给用量看板的日志元数据，不读取请求体和响应体。 */
@Data
public class CallLogSyncRow {
    private Long id;
    private Long keyId;
    private String keyName;
    private String endpoint;
    private String model;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private Integer cachedTokens;
    private BigDecimal tokensPerSec;
    private LocalDateTime startedAt;
    private Long durationMs;
    private Integer statusCode;
    private String errorMsg;
}
