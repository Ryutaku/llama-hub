package com.llama.hub.model;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 网关动态设置项（键值表 t_gateway_setting）：管理界面修改后即时生效，免重启。
 */
@Data
public class GatewaySetting {
    private Long id;
    private String name;
    /** 列名用 setting_value：value 是 H2 2.x 保留字 */
    private String settingValue;
    private LocalDateTime updatedAt;
}
