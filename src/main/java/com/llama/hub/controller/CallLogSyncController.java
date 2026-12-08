package com.llama.hub.controller;

import com.llama.hub.mapper.CallLogMapper;
import com.llama.hub.model.CallLogSyncRow;
import com.llama.hub.service.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 复用管理端 Session 和 IP 白名单，按落库 ID 同步，避免长请求晚结束时漏采。 */
@RestController
@RequiredArgsConstructor
public class CallLogSyncController {
    private static final int MAX_BATCH_SIZE = 1000;
    private final CallLogMapper callLogMapper;

    @GetMapping("/api/admin/logs/sync")
    public SyncPage sync(@RequestParam(defaultValue = "0") long afterId,
                         @RequestParam(required = false) Long untilId,
                         @RequestParam(defaultValue = "500") int size) {
        if (afterId < 0 || (untilId != null && untilId < 0) || size < 1 || size > MAX_BATCH_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST.value(), "Invalid log cursor or batch size");
        }
        long upper = untilId == null ? callLogMapper.findMaxId() : untilId;
        if (afterId > upper) {
            throw new ApiException(HttpStatus.CONFLICT.value(), "Log cursor exceeds source maximum ID");
        }
        List<CallLogSyncRow> batch = callLogMapper.selectSyncBatch(afterId, upper, size + 1);
        boolean hasMore = batch.size() > size;
        List<CallLogSyncRow> content = hasMore ? batch.subList(0, size) : batch;
        long nextId = content.isEmpty() ? afterId : content.getLast().getId();
        return new SyncPage(content, nextId, upper, hasMore);
    }

    public record SyncPage(List<CallLogSyncRow> content, long nextId, long untilId, boolean hasMore) {}
}
