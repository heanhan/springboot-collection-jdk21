# springboot-gateway

Spring Cloud Gateway 统一入口（WebFlux）：**可配置统一鉴权** + Nacos 负载均衡路由 + 全局 CORS + 请求追踪 ID + Redis 限流。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| 网关 | Spring Cloud Gateway（spring-cloud 2025.0.0 BOM） |
| 注册与配置 | Nacos 3.x Discovery + Config（命名空间 `springboot-jdk21`） |
| 鉴权 | `spring-boot-starter-oauth2-resource-server`（NimbusReactiveJwtDecoder JWK 离线验签） |
| 限流 | RequestRateLimiter + Redis（按真实客户端 IP） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| Nacos | 172.16.75.105:8848（gRPC 9848；管理平台 http://172.16.75.105:8080/） | `nacos / nacos`；命名空间 `springboot-jdk21`（`843357a7-a777-432e-8177-4cd4b695b5fb`） |
| Redis（限流） | 172.16.75.105:6379 | 密码 `abcd@123456` |
| 授权中心 | http://localhost:9000（JWK：`/.well-known/jwks.json`） | 业务账号见下文 |

依赖服务：`oauth-auth-service`（9000）与 `portal-service`（9100）需先启动并注册到同一 Nacos 命名空间 `springboot-jdk21`（`843357a7-a777-432e-8177-4cd4b695b5fb`，`DEFAULT_GROUP`）。

## 三、默认账号（经网关登录）

| 账号 | 密码 | 说明 |
|---|---|---|
| `admin` | `admin123` | 授权中心超管（ADMIN） |
| `user` | `admin123` | 普通用户（USER） |

```bash
# 经网关登录拿双 Token（白名单路径，无需鉴权）
curl -X POST http://localhost:8080/auth/login \
  -H 'Content-Type: application/json' -d '{"username":"admin","password":"admin123"}'
```

## 四、启动

```bash
mvn clean package -pl springboot-gateway -am -DskipTests
java -jar springboot-gateway/target/portal-gateway.jar
# 或 IDE 直接运行 GatewayApplication
```

- 端口 **8080**，验证：`curl http://localhost:8080/actuator/health`

## 五、路由与鉴权

| 路由 | 目标 | 匹配 |
|---|---|---|
| oauth-auth | `lb://oauth-auth-service`（Nacos） | `/auth/**`、`/oauth/**`、`/.well-known/**` |
| portal-service | lb://portal-service（Nacos） | `/portal/**`（保留 context-path） |

**统一鉴权（`gateway.auth` 配置块）**：
- `AuthGlobalFilter`：白名单放行 → 无条件剥离客户端伪造的 `X-User-Id`/`X-Username` 头 → JWK RS256 验签 + `tokenType=access` 校验 → 透传 `Authorization` 下传（下游 starter 自行复验，不信任网关头）；
- `enabled: false` 退化为纯路由（仍剥离伪造头）；`ignore-paths` 白名单覆盖授权中心公开端点、SSO 浏览器会话链路、portal 公开端点、`/actuator/**`；
- 网关只做粗粒度验签，细粒度权限由授权中心动态鉴权与下游 `@PreAuthorize` 承担。

架构详解见 [INTEGRATION.md 第七章](../springboot-oauth/springboot-oauth-auth/INTEGRATION.md)。

## 六、代码结构

```
com.example.gateway
├── config            GatewayAuthProperties / GatewayConfig（permit-all 安全链、ipKeyResolver）
└── filter            AuthGlobalFilter（鉴权）/ RequestIdGlobalFilter（追踪 ID）
```

## 七、Nacos 配置与注意事项

- 本地 `application.yml` 仅保留 `portal-gateway`、`dev` profile、Nacos Config 与 Discovery 引导参数。
- Config 与 Discovery 均使用 `springboot-jdk21` 命名空间（`843357a7-a777-432e-8177-4cd4b695b5fb`）与 `DEFAULT_GROUP`。

| data-id | 内容 |
|---|---|
| `portal-gateway.yml` | 8080 端口、两条 `lb://` 路由、CORS、Redis 限流、Actuator、`gateway.auth` |
| `portal-gateway-dev.yml` | Redis 地址与密码 |

- WebFlux 引入 security 依赖后默认拦截全部请求，已由 `GatewayConfig` 的 permit-all `SecurityWebFilterChain` 放开，鉴权统一走 GlobalFilter。
- CORS 允许前端开发地址 `http://localhost:5180` / `http://127.0.0.1:5180`（portal-web）。
- 路由、限流参数与 JWK 地址等启动期绑定配置变更后需要重启，不能仅依赖 `refresh-enabled`。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)：配置字面量不使用 `${...}` 占位符；Nacos Config 仅允许显式 `spring.config.import`，禁止工程外置 config 文件。