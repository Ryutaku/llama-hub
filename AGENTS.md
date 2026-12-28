# llama-hub 项目说明

## 项目定位

llama-hub（目录名 llama-hub，artifact 名 llama-hub）是 185 模型服务的 OpenAI 兼容 API 网关与管理控制台：

- 网关（数据面）：`/v1/*` 反向代理，默认上游 `http://192.168.2.185:18082`，含 API Key 认证、用量限额、调用日志统计
- 多上游路由：库表 `t_model_route`（路由）+ `t_gateway_default_upstream`（默认上游）为唯一事实源，由 `ModelRouteService` 维护、`UpstreamRouter` 持有不可变快照原子替换，管理端改后即时生效免重启；按**模型名精确匹配**转发，未命中走默认上游；`/v1/**`（`ProxyService`）与 `/v1/responses`（`ResponsesProxyService`）共用 `UpstreamRouter`；`GET /v1/models` 在多上游时合并各上游列表（只保留 `resolve(id)` 属于该上游的条目）。`gateway.upstream` / `gateway.upstream-api-key` / `gateway.model-routes` 仅在对应表为空时作启动种子导入一次
- 管理界面：Vue 3 SPA（GitHub Light 风格）：仪表盘、API Keys、路由管理、调用日志、用量统计、审计日志

## 技术栈

- JDK 21
- Spring Boot 4.1.0：starter-web + starter-webflux（WebClient 做代理转发与 SSE 透传）
- 持久化：MyBatis（`mybatis-spring-boot-starter` 3.0.5，SQL 全部在 `src/main/resources/mybatis/*.xml`）+ PageHelper（`pagehelper-spring-boot-starter` 2.1.0，h2 方言）+ H2 文件模式（`./data/llama-hub.mv.db`）；建表 SQL 在 `mybatis/SchemaMapper.xml`，启动时幂等执行（`SchemaInitializer`）
- MyBatis 为显式装配（`config/MyBatisConfig`：SqlSessionFactory + DataSourceTransactionManager + MapperScannerConfigurer + PageInterceptor）：Spring Boot 4 的自动配置求值时序与 mybatis-spring-boot starter 不兼容（`@ConditionalOnSingleCandidate(DataSource)` 评估不到 DataSource bean），不要改回自动装配
- 密码：spring-security-crypto（BCrypt）；Key 明文副本 AES 加密存储
- 前端：Vue 3 + Vite + Tailwind CSS，GitHub Light 主题，无 vue-router（Tab 切换）
- 构建：Maven；打包前必须先构建前端（vite outDir → `src/main/resources/static`）

## 运行与部署约定

- **部署服务器：内网开发服务器 189**（`192.168.2.189:22`，root 免密），部署目录 `/home/monitor/deployments/llama-hub`；185 只是模型上游（网关纯 HTTP 访问，不 SSH），不是本项目部署位置
- 服务端口 18443；对外经 nginx 9090 反代（SSE 必须 `proxy_buffering off`）
- 分离打包：jar（class + mybatis mapper XML）+ `lib/` + `resources/`（application.yml + static/）平级，PropertiesLauncher，`java -jar llama-hub.jar` 零参数启动，不加启动参数；mapper XML 不进外置 resources/，改 SQL 即换 jar
- 前端改动必须先 `npm run build` 再 `mvn package`；静态产物不进 jar，在 `resources/static/`
- 日志：`logs/llama-hub.log`
- 可配置项在 `resources/application.yml` 的 `gateway.*` 段：`upstream`、`upstream-api-key`、`model-routes`（每条 `models` + `upstream` + `upstream-api-key`）——这三项现为启动种子，路由与默认上游以库表为准、在管理界面维护；`key.encryption-key`（建议环境变量覆盖）、`log.retention-days`、`log.body-enabled`、`admin.allowed-ips`
- 路由管理接口：`/api/admin/routes`（GET/POST/PUT/DELETE）、`/api/admin/routes/{id}/test`、`/api/admin/default-upstream`（PUT）、`/api/admin/upstream/statuses`（全上游健康列表）；上游 Key 响应只回显掩码
- 详细记录问答：开关存 `t_gateway_setting.log.detail-enabled`（`log.body-enabled` 为启动种子），开启后 `call_log.question/answer` 记录提问与回答原文（流式回答逐块拼接）；界面无入口，靠隐匿 URL `GET /gw/qd?token=<gateway.log.detail-token>&enabled=true|false` 切换（token 仅服务器配置，错误/缺失返 404，写审计 `LOG_DETAIL_UPDATE`）；开关关闭时 `/api/admin/logs` 不下发问答与报文体字段

## 包与模块约定

- 统一包名 `com.llama.hub`：config / controller / filter / mapper / model / service / util / web，`responses` 为 Responses API 子包
- 管理端 API 一律 `/api/admin/**` 前缀，复用现有会话认证（AdminSessionFilter）与 IP 白名单（IpWhitelistFilter）

## 上游（185 上的模型服务）

- 默认上游 `http://192.168.2.185:18082`：Strata（`strata@iq3s-single.service`，GPU0），模型名 `qwen3`（别名 `iq3-s` / `qwen3.8-flash`）
- `glimmer` 路由 `http://192.168.2.185:18086`：llama.cpp `llama-glimmer.service`（GPU1，Muse-Glimmer-1.5-30B-IQ4_XS + dflash 草稿头 + mmproj，`n_ctx 65536`），鉴权用该实例自己的 key（185 `/etc/llama-cpp/glimmer.env` 的 `LLAMA_API_KEY`）
- `qwen4` 路由 `http://127.0.0.1:18085`：189 本机端口，由 `llama-hub-qwen4-tunnel.service`（`ssh -N` 转发到 185 环回）提供
- 上游的启停、参数、日志全在 185 本机（systemd + `/etc/llama-cpp`、`/etc/strata`），本项目不参与；详见运维记录 `ops/ai-185.md`

## 审计约定

- 管理端敏感操作一律写 `audit_log`
- 审计日志保留 180 天，随 `LogCleanerService` 清理

## 安全约定

- 管理端 API 受会话 + `gateway.admin.allowed-ips` 白名单保护
- `gateway.key.encryption-key` 建议通过环境变量覆盖，不落默认值

## 验证约定

- 网关：发真实 `/v1/chat/completions`（含流式）验证转发、认证与 usage 统计，不能只探 `/health`
