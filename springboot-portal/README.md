# springboot-portal

企业门户后端（9100，context-path `/portal`）：应用接入、SSO 票据、消息待办、收藏、审计与监控；**首个接入 `oauth-security-springboot-starter` 的示例服务**，业务代码零 Security 配置。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21，Undertow） |
| ORM | MyBatis-Plus 3.5.7 + MySQL |
| 鉴权 | [oauth-security-springboot-starter](../springboot-common-starter/oauth-security-springboot-starter/README.md)（JWK 验签 + Redis 登录态校验 + `UserContextHolder`/`@CurrentUser`） |
| 注册与配置 | Nacos 3.x Discovery + Config（命名空间 `springboot-jdk21`） |
| 登录体系 | 统一代理授权中心 `springboot-oauth-auth`，门户不保存用户名密码 |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL | 172.16.75.105:3306，库 `portal` | `root / abcd@123456` |
| Redis | 172.16.75.105:6379，database 0（与授权中心共享） | 密码 `abcd@123456` |
| Nacos | 172.16.75.105:8848（管理平台 http://172.16.75.105:8080/） | `nacos / nacos`；命名空间 `springboot-jdk21`（`843357a7-a777-432e-8177-4cd4b695b5fb`） |
| 授权中心 | http://localhost:9000（需先启动） | 见下文业务账号 |

**初始化数据库**：`spring.sql.init.mode: never`，首次手动执行
`src/main/resources/sql/schema.sql`（含 `CREATE DATABASE IF NOT EXISTS portal`）与 `data.sql`。

## 三、默认账号（授权中心签发）

| 账号 | 密码 | 角色 | 门户能力 |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | 全部：应用/公告管理、审计、监控 |
| `user` | `admin123` | USER | 普通门户功能 |

Access Token 由前端保存在内存；Refresh Token 走 HttpOnly + SameSite=Lax Cookie（`portal_refresh_token`）。

## 四、启动

```bash
# 先启动授权中心（9000），再启动门户
mvn clean package -pl springboot-portal -am -DskipTests
java -jar springboot-portal/target/portal-service.jar
# 或 IDE 直接运行 PortalApplication
```

- 端口 **9100**，context-path **`/portal`**
- 直连验证（无网关形态）：登录 `POST /portal/api/auth/login` → 带 Bearer 访问 `/portal/api/auth/current`
- 经网关（8080）访问：`/portal/api/**` 由 gateway 路由并粗粒度验签

## 五、主要接口

| 接口组 | 前缀（含 context-path） | 说明 |
|---|---|---|
| 认证代理 | `/portal/api/auth/login|refresh|logout|captcha|current` | 代理授权中心，刷新走 Cookie |
| SSO | `/portal/api/sso/exchange` | 60 秒一次性 Redis 票据原子消费 |
| 应用 | `/portal/api/apps/**`、`/api/favorites` | 应用接入、收藏、最近访问（ADMIN 管理） |
| 工作台 | `/portal/api/dashboard` | 统计、应用排行、QPS、错误率、延迟 |
| 待办 / 公告 | `/portal/api/todos/**`、公告接口 | 消息待办与公告（ADMIN 发布） |
| 审计 / 监控 | `/portal/api/audit/**`、`/api/monitor/**` | ADMIN 专属 |
| 个人资料 | `/portal/api/profile/**` | 当前用户资料 |

```bash
TOKEN=$(curl -s -X POST http://localhost:9100/portal/api/auth/login \
  -H 'Content-Type: application/json' -d '{"username":"admin","password":"admin123"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["result"]["accessToken"])')
curl http://localhost:9100/portal/api/auth/current -H "Authorization: Bearer $TOKEN"
```

## 六、已登记应用

| appKey | 访问地址 | SSO | 说明 |
|---|---|---|---|
| `mybatis-plus` | `http://localhost:5190` | 是 | MyBatis-Plus 学习台，前端项目 `/Users/zhaojh/FrontProjects/springboot-mybatis-plus-web` |

`src/main/resources/sql/data.sql` 已同步登记该应用。门户点击应用时生成一次性 `portal_ticket`，学习台通过 `/portal/api/sso/exchange` 原子消费票据并建立本地用户上下文。

## 七、代码结构

```
com.example.portal
├── controller        Auth/App/Sso/Dashboard/Todo/Announcement/Audit/Monitor/Profile
├── service / impl    业务分层（当前用户一律 UserContextHolder.getRequired()）
├── mapper            MyBatis-Plus
├── interceptor       PortalAccessInterceptor（访问日志）
└── config            OAuthGatewayService / AuthCookieService 等登录代理业务
```

## 八、Nacos 配置与注意事项

- 本地 `application.yml` 只保留 `portal-service`、`dev` profile、Nacos Config 引导和 Nacos Discovery 参数，不保存 MySQL / Redis 业务配置。
- Config 与 Discovery 均使用命名空间 `springboot-jdk21`（`843357a7-a777-432e-8177-4cd4b695b5fb`）与 `DEFAULT_GROUP`。

| data-id | 内容 |
|---|---|
| `portal-service.yml` | 9100 端口、`/portal` context-path、Jackson、MyBatis-Plus、`portal.*`、`oauth.security`、Knife4j |
| `portal-service-dev.yml` | MySQL、Redis、Hikari 连接池 |

- `refresh-enabled: true` 不等于所有配置都能热更新；数据源、Cookie 安全属性等启动期绑定项变更后需要重启。
- **接入子应用的前提**：`portal-service.yml` 的 `oauth.security.ignore-urls` 必须包含 `/api/sso/exchange`（经网关访问时 `gateway.auth.ignore-paths` 同步加 `/portal/api/sso/exchange`）。该接口靠一次性票据本身鉴权，子应用前端不持有门户 Access Token，未白名单会直接 401。
- 前端独立维护于 `/Users/zhaojh/FrontProjects/portal-web`（Vue 3 + Vite，开发端口 5180）。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)：配置字面量不使用 `${...}` 占位符；Nacos Config 仅允许显式 `spring.config.import`，禁止工程外置 config 文件。