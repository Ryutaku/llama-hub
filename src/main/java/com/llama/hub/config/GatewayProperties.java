package com.llama.hub.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "gateway")
public class GatewayProperties {

    private String upstream = "http://127.0.0.1:18082";
    private String upstreamApiKey;

    private List<ModelRoute> modelRoutes = new ArrayList<>();

    private Log log = new Log();

    private Admin admin = new Admin();

    @Getter
    @Setter
    public static class ModelRoute {
        private List<String> models = new ArrayList<>();
        private String upstream;
        private String upstreamApiKey;
    }

    @Getter
    @Setter
    public static class Log {
        private int retentionDays = 90;
        private boolean bodyEnabled = false;
        /** 隐匿开关端点的访问口令（URL 传参用）；空 = 端点禁用。真实值只写在服务器侧配置，仓库留空 */
        private String detailToken = "";
    }

    @Getter
    @Setter
    public static class Admin {
        private String allowedIps = "";
    }
}
