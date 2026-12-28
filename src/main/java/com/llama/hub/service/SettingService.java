package com.llama.hub.service;

import com.llama.hub.config.GatewayProperties;
import com.llama.hub.config.SchemaInitializer;
import com.llama.hub.mapper.SettingMapper;
import com.llama.hub.model.GatewaySetting;
import com.llama.hub.model.LogDetailSettingInfo;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 网关动态设置：以 H2 表 t_gateway_setting 为唯一事实源，管理界面修改后即时生效（免重启）。
 * log.detail-enabled 启动时以 gateway.log.body-enabled 为种子导入一次；
 * 值缓存在内存（AtomicBoolean），网关转发热路径每次请求读取不落库。
 */
@Service
@Slf4j
public class SettingService {

    public static final String KEY_LOG_DETAIL_ENABLED = "log.detail-enabled";

    private final SettingMapper settingMapper;
    private final GatewayProperties gatewayProperties;

    /** 开关热路径缓存：仅启动装载与管理端修改时更新 */
    private final AtomicBoolean logDetailEnabled = new AtomicBoolean(false);

    /** schemaInitializer 参数只为保证建表先于本服务的种子装载执行 */
    public SettingService(SettingMapper settingMapper, GatewayProperties gatewayProperties,
                          SchemaInitializer schemaInitializer) {
        this.settingMapper = settingMapper;
        this.gatewayProperties = gatewayProperties;
    }

    @PostConstruct
    public void init() {
        GatewaySetting row = settingMapper.findByName(KEY_LOG_DETAIL_ENABLED);
        if (row == null) {
            row = new GatewaySetting();
            row.setName(KEY_LOG_DETAIL_ENABLED);
            row.setSettingValue(String.valueOf(gatewayProperties.getLog().isBodyEnabled()));
            row.setUpdatedAt(LocalDateTime.now());
            settingMapper.insert(row);
            log.info("Seeded setting {}={} from gateway.log.body-enabled into t_gateway_setting",
                    KEY_LOG_DETAIL_ENABLED, row.getSettingValue());
        }
        logDetailEnabled.set(Boolean.parseBoolean(row.getSettingValue()));
    }

    /** 转发热路径：当前是否详细记录问答（内存值，不查库） */
    public boolean isLogDetailEnabled() {
        return logDetailEnabled.get();
    }

    public LogDetailSettingInfo getLogDetailSetting() {
        GatewaySetting row = settingMapper.findByName(KEY_LOG_DETAIL_ENABLED);
        if (row == null) {
            return new LogDetailSettingInfo(logDetailEnabled.get(), null);
        }
        return new LogDetailSettingInfo(Boolean.parseBoolean(row.getSettingValue()), row.getUpdatedAt());
    }

    /** 修改开关：落库并刷新内存缓存，即时生效（调用方负责写审计日志） */
    public LogDetailSettingInfo setLogDetailEnabled(boolean enabled) {
        LocalDateTime now = LocalDateTime.now();
        GatewaySetting row = settingMapper.findByName(KEY_LOG_DETAIL_ENABLED);
        if (row == null) {
            row = new GatewaySetting();
            row.setName(KEY_LOG_DETAIL_ENABLED);
            row.setSettingValue(String.valueOf(enabled));
            row.setUpdatedAt(now);
            settingMapper.insert(row);
        } else {
            settingMapper.updateValue(KEY_LOG_DETAIL_ENABLED, String.valueOf(enabled), now);
        }
        logDetailEnabled.set(enabled);
        log.info("Log detail recording (question/answer) {}", enabled ? "enabled" : "disabled");
        return new LogDetailSettingInfo(enabled, now);
    }
}
