package com.llama.hub.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 「详细记录问答」开关状态：enabled 为当前值，updatedAt 为最近一次修改时间。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LogDetailSettingInfo {
    private boolean enabled;
    private LocalDateTime updatedAt;
}
