package com.llama.hub.model;

import lombok.Data;

/** 默认上游视图对象；Key 只回显掩码 */
@Data
public class DefaultUpstreamInfo {
    private String upstream;
    private String apiKeyMasked;
}
