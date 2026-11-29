# springboot-oauth-auth · 统一登录鉴权授权中心

全项目统一的**登录 / 鉴权 / 授权中心**：所有业务系统的认证与授权集中于此，部署时一个服务对外提供。
基于 **Spring Boot 3.5.16 + Spring Security 6 + 手写标准 OAuth2.0 端点**，Redis 双 Token、MySQL RBAC、
账号密码登录与浏览器单点登录（SSO）并存，外部系统以标准 OAuth2 客户端或 JWK 离线验签方式接入。

- 外部系统接入指南：[INTEGRATION.md](INTEGRATION.md)
- 管理前端使用指南：`/Users/zhaojh/FrontProjects/admin-web/README.md`（admin-web 已迁出本仓库，独立维护）
- 接口文档（启动后）：`http://localhost:9000/doc.html`（knife4j）

---

## 一、技术栈

| 组件 | 选型 | 说明 |
| --- | --- | --- |
| 基础框架 | Spring Boot 3.5.16 / JDK 21 | 继承根 pom 统一版本，jakarta 命名空间 |
| 安全框架 | Spring Security 6.5 | 双 SecurityFilterChain，`@EnableMethodSecurity`（secured/jsr250） |
| OAuth2 | 手写标准端点（RFC 6749） | 不依赖已 EOL 的 spring-security-oauth2，也不引入 Spring Authorization Server |
| JWT | jjwt 0.12.5，RS256（RSA 2048） | 授权中心持私钥签发，资源服务器持公钥（JWK）离线验签 |
| ORM | Spring Data JPA / Hibernate 6.2 | 雪花 ID（`SnowflakeIdGenerator`，`@GenericGenerator(type=...)`） |
| 数据库 | MySQL（mysql-connector-j） | 9 张表，schema.sql + data.sql 初始化 |
| 缓存 | Redis（Lettuce） | 双 Token 存储 / 黑名单 / 授权码 / 验证码 / 失败计数 / 用户信息缓存 |
| 注册与配置 | Nacos Discovery + Config（spring-cloud-alibaba 2025.0.0.0） | `springboot-jdk21` 命名空间；服务名 `oauth-auth-service` |
| Web 容器 | Undertow | 排除 Tomcat |
| 文档 | knife4j 4.4.0 + springdoc 2.8.13 | `/doc.html`、`/v3/api-docs` |
| 工具 | Lombok、MapStruct、Hutool、fastjson2 | 构造器注入，中文注释，代码语法保持 JDK 8 习惯 |

---

## 二、总体架构

### 双 Security 过滤链（SecurityConfig）

```
请求 ──▶ Chain 1（@Order(1)，Session + formLogin）
         匹配：/oauth/authorize、/oauth/authorize/**、/sso/**、/sso-login.html、/sso-consent.html
         未登录 ──▶ 302 /sso-login.html ──登录成功──▶ SavedRequest 跳回原 authorize 请求
         已登录 ──▶ 复用会话（SSO 核心：登录一次，多客户端共享）

     ──▶ Chain 2（@Order(2)，默认，STATELESS）
         其余全部路径：白名单放行 → JwtAuthenticationFilter（解析/验签/黑名单/Redis 二次校验）
         → DynamicAuthorizationFilter（URL+方法 → 权限码动态比对）→ AuthorizationFilter
```

- Chain 1 服务于**浏览器授权码链路**（人机交互，Cookie 会话）；
- Chain 2 服务于**API 链路**（前后端分离 / 服务间调用，Bearer JWT）；
- 两条链签发的 Token 完全一致，资源服务器无需区分来源。

### 请求鉴权流程（Chain 2）

1. 白名单 URL（`security.ignore.urls`）直接放行；
2. `JwtAuthenticationFilter`：取 `Authorization: Bearer xxx` → RS256 验签 → 黑名单检查 → Redis 存在性二次校验 → 构建 `SecurityUser` 写入 SecurityContext；
3. `DynamicAuthorizationFilter`：按 `sys_permission` 的 `url + method -> perm_code` 规则（`DynamicPermissionCache` 启动加载）比对用户权限，命中规则但无权限抛 403；未命中规则视为不纳入接口权限管控，已认证即可访问；
4. 异常统一由 `JwtAuthenticationEntryPoint`（401）/ `JwtAccessDeniedHandler`（403）返回 JSON。

---

## 三、目录结构

```
src/main/java/com/example/oauth/
├── OAuthApplication.java        # 启动类
├── common/                      # ResultBody 统一返回、BizException、错误码枚举、全局异常处理
├── config/                      # SecurityConfig（双过滤链）、JwtProperties、SecurityProperties、
│                                # RsaKeyProvider（RSA 密钥）、RedisConfig、CorsConfig、
│                                # SnowflakeIdGenerator、SwaggerConfig（OpenAPI）
├── controller/                  # /auth 认证、/admin/** RBAC 与客户端管理、/user/profile、JWK 端点
├── dto/ vo/                     # 出入参模型
├── entity/ repository/          # JPA 实体（9 表）与仓储（含 OAuthApproval 授权记录）
├── oauth2/                      # 标准 OAuth2 端点（本次改造新增）
│   ├── OAuthAuthorizeController # /oauth/authorize + /info + /approve（授权码入口/确认页信息/确认授权，含授权记忆）
│   ├── OAuthTokenController     # /oauth/token 统一令牌端点（三种 grant_type，含 openid 时发 id_token）
│   ├── OidcController           # /.well-known/openid-configuration + /userinfo（OIDC 兼容层）
│   ├── OAuthCodeService         # 授权码 Redis 存取（一次性原子消费，TTL 60s）
│   ├── OAuthCodeInfo            # 授权码携带信息（userId/clientId/redirectUri/scope/PKCE/nonce）
│   ├── OAuthTokenVO             # RFC 6749 标准令牌响应
│   ├── OAuth2Exception / Handler# 局部 RFC 错误处理（@Order 最高优先级，不影响全局异常处理）
│   └── OAuthProperties          # oauth.code-expire 配置
├── security/                    # SecurityUser、UserDetailsServiceImpl、JWT/动态鉴权过滤器、
│                                # 登录成功/失败/登出处理器、401/403 处理器、动态权限缓存
└── service/ + impl/             # TokenService（双 Token）、OAuthClientService、CaptchaService、
                                 # LoginAttemptService、UserService、RBAC 管理服务等
src/main/resources/
├── application.yml              # 应用名 / dev profile / Nacos Config 与 Discovery 引导（全部字面量）
├── sql/schema.sql + data.sql    # 建表与种子数据（dev 通过 Nacos 配置每次启动重建）
└── static/sso-login.html        # SSO 登录页；sso-consent.html 授权确认页
```

---

## 四、核心机制

### 1. RSA 双 Token（TokenServiceImpl）

| Token | 默认有效期 | 用途 |
| --- | --- | --- |
| Access Token | 1800 秒（30 分钟） | 接口访问，`Authorization: Bearer xxx` |
| Refresh Token | 604800 秒（7 天） | 静默续签，刷新时**旋转**（旧令牌进黑名单并删除） |

- **签名**：RS256 非对称。`RsaKeyProvider` 读取 `jwt.rsa.private-key/public-key`（Base64），留空则启动自动生成（仅开发，重启失效）；`kid=oauth-auth-rsa-key`。
- **Redis Key 设计**：

| Key | 值 | TTL |
| --- | --- | --- |
| `oauth:access:{userId}:{jti}` | Access Token | access-expire |
| `oauth:refresh:{userId}:{jti}` | Refresh Token | refresh-expire |
| `oauth:blacklist:{sha256(token)}` | "1" | 令牌剩余有效期 |
| `oauth:user:{userId}` | SecurityUser JSON | access-expire |
| `oauth:client:{clientId}:{jti}` | 客户端令牌 | 客户端有效期 |
| `oauth:code:{code}` | 授权码信息 JSON | oauth.code-expire（60s） |

- **校验双保险**：JWT 验签 + Redis 存在性校验（支持服务端踢人/吊销）；登出时双 Token 均进黑名单。
- **JWT Claims**：用户令牌含 `userId/username/nickname/roles/permissions/tokenType/jti/sub`，并统一含 `iss`（= `jwt.issuer`）；授权码模式签发的额外含 `client_id/scope/aud`（aud=client_id，刷新时保留）；客户端令牌含 `clientId/scopes/tokenType=client` 与 `iss/aud`。
- **ID Token**（OIDC）：授权范围含 `openid` 时额外签发，同一 RS256 密钥签名、header 带 `kid`，claims 为 `iss/sub(=userId 字符串)/aud/azp/nonce/name/preferred_username/scope/tokenType=id`，有效期与 Access Token 一致。

### 2. OAuth2.0 三种授权模式（/oauth/token）

客户端认证支持 **HTTP Basic 头**与**表单参数**两种方式（Basic 优先）；响应统一 RFC 6749 格式
`{access_token, token_type, expires_in, refresh_token, scope}`，错误 `{error, error_description}`。

| grant_type | 流程 | 关键点 |
| --- | --- | --- |
| `authorization_code` | 浏览器授权拿 code → 后端换双 Token | code 一次性（换取即删）、60s 过期、redirect_uri 精确匹配、可选 PKCE S256；scope 含 openid 时额外返回 `id_token` |
| `refresh_token` | 刷新令牌旋转续期 | 旧刷新令牌进黑名单，返回全新双 Token；原范围含 openid 时附带新 `id_token` |
| `client_credentials` | client_id + client_secret 换机器令牌 | 无刷新令牌，有效期取客户端 accessTokenValidity |

客户端是否可用某模式由 `oauth_client.grant_types`（逗号分隔）控制；`authenticateClient` 统一校验凭证/状态/模式。

### 3. 授权码 + SSO 时序

```
外部系统 ──302──▶ GET /oauth/authorize?response_type=code&client_id=..&redirect_uri=..&scope=..&state=..[&nonce=..]
授权中心：未登录 → /sso-login.html → POST /sso/login（会话）→ 跳回 authorize
        已登录且首次/范围扩大 → /sso-consent.html（fetch /oauth/authorize/info 渲染客户端与权限）→ approve
        已登录且已授权过（授权记忆）→ 直接签发 code 并 302 回客户端（不弹同意页）
外部系统回调收到 code+state → 后端 POST /oauth/token 换双 Token → JWK 验签建立本地会话
```

- 校验顺序：client_id / redirect_uri 失败**直接报错不重定向**（RFC 4.1.2.1）；其余错误重定向回客户端携带 error；
- 拒绝授权返回 `error=access_denied`；`state` 全程透传；
- PKCE：authorize 携带 `code_challenge`（仅 S256），换令牌必须提供匹配的 `code_verifier`，校验失败授权码同样作废；
- `/sso/logout` 销毁会话；会话有效期内访问其他客户端 authorize 免登录（SSO）；
- **一次性凭证原子消费**：授权码与刷新令牌均为 Redis Lua 脚本一次完成「读取并删除」（`AtomicRedisOps`），并发重放只有一个请求成功，其余返回 `invalid_grant`；
- **刷新令牌绑定客户端**：`refresh_token` 只能由签发它的客户端使用（令牌 `client_id` 须等于当前认证客户端），门户登录签发的无 `client_id` 令牌不能经 `/oauth/token` 刷新；
- **CSRF 防护**（Chain 1 开启）：登录、登出、同意授权三类 POST 需携带 CSRF 令牌——服务端写入 `XSRF-TOKEN` Cookie（非 HttpOnly），页面以 `X-XSRF-TOKEN` 头或 `_csrf` 参数带回；认证成功时令牌重新生成；缺失或不匹配返回 403；
- **黑名单键**：令牌的 SHA-256 十六进制摘要（非 `hashCode`，避免碰撞误判）；
- **同意页授权记忆**（`oauth_approval` 表）：用户同意后按（用户，客户端）记录授权范围；再次授权且范围未扩大时直接发码回跳，不再弹同意页（记录取并集，跨 SSO 会话持久）；`prompt=consent` 可强制弹确认页；
- **OIDC 兼容层**：`/.well-known/openid-configuration` 返回服务元数据（各端点 = `jwt.issuer` + 固定路径）；`/userinfo` 以 Bearer access token 返回 `sub/preferred_username/name/picture/email/phone/roles/permissions`；`openid/profile/email` 为保留 scope，无需客户端注册即可请求；`nonce` 随授权码透传写入 id_token（详见 INTEGRATION.md 第七章）。

### 4. RBAC 与动态 URL 鉴权

- 模型：用户 ↔ 角色 ↔ 权限 / 菜单（多对多，关联表）；
- `sys_permission` 的 `type=3`（接口权限）记录 `url + method -> perm_code`，启动时由 `DynamicPermissionCache` 加载（当前 38 条），`DynamicAuthorizationFilter` 运行时 Ant 风格匹配；
- 用户权限 = 角色编码（`ROLE_` 前缀）+ 权限码，随 JWT 下发，资源服务器可直接映射 authorities；
- 管理接口 `/admin/**` 全部纳入动态鉴权（需 `sys:user:* / sys:role:* / sys:perm:* / sys:menu:* / sys:client:*` 权限）。

### 5. 登录保护

- **图形验证码**：`/auth/captcha`（Hutool 生成，Redis 存储 120s），`security.captcha.enabled` 开关（默认关闭）；
- **失败锁定**：连续失败 5 次锁定 30 分钟（`security.login`，Redis 计数），JSON 登录与 SSO 表单登录共用；
- **密码存储**：BCrypt；超管 `admin/admin123` 由 data.sql 种子。

---

## 五、API 端点总览

### 认证（/auth，Chain 2）

| 端点 | 方法 | 说明 | 认证 |
| --- | --- | --- | --- |
| `/auth/captcha` | GET | 图形验证码（captchaKey + Base64 图片） | 否 |
| `/auth/login` | POST | 账密登录（JSON），返回双 Token（TokenVO） | 否 |
| `/auth/form-login` | POST | 账密登录（表单，Security 处理），返回双 Token | 否 |
| `/auth/register` | POST | 自助注册（默认 USER 角色） | 否 |
| `/auth/refresh` | POST | 刷新双 Token（JSON：refreshToken） | 否 |
| `/auth/logout` | POST | 登出（Header Refresh-Token 或参数 refreshToken，双 Token 进黑名单） | 否 |
| `/auth/current` | GET | 当前用户信息 + 角色 + 权限 | 是 |
| `/auth/menus` | GET | 当前用户菜单树 | 是 |

### OAuth2（/oauth、/sso）

| 端点 | 方法 | 说明 | 认证 |
| --- | --- | --- | --- |
| `/oauth/authorize` | GET | 授权码入口（Chain 1 会话） | 浏览器会话 |
| `/oauth/authorize/info` | GET | 授权确认页信息（clientName/scopes/当前用户） | 浏览器会话 |
| `/oauth/authorize/approve` | POST | 确认/拒绝授权，返回 redirectUrl | 浏览器会话 + CSRF |
| `/oauth/token` | POST | 统一令牌端点（三种 grant_type，表单） | 客户端凭证 |
| `/.well-known/openid-configuration` | GET | OIDC Discovery（服务元数据，端点地址均基于 jwt.issuer） | 否 |
| `/userinfo` | GET | OIDC UserInfo（标准声明 + roles/permissions） | 是（Bearer access token） |
| `/oauth/token_key`、`/.well-known/jwks.json` | GET | JWK 公钥集合（资源服务器验签） | 否 |
| `/sso/login` | POST | SSO 表单登录（Security 处理，跳回原请求） | 否（需 CSRF 令牌） |
| `/sso/logout` | POST | SSO 登出（销毁会话） | 否（需 CSRF 令牌） |
| `/sso-login.html`、`/sso-consent.html` | GET | SSO 登录页 / 授权确认页 | 否 |

### 管理（/admin，需对应权限）与个人（/user/profile）

| 端点 | 说明 |
| --- | --- |
| `/admin/users`（GET/POST/PUT）、`/{id}`（GET/DELETE）、`/{id}/status`、`/{id}/password`、`/{id}/roles`（GET/PUT） | 用户 CRUD、启禁用、重置密码、分配/查询角色 |
| `/admin/roles`（CRUD）、`/all`、`/{id}/permissions`（GET/PUT）、`/{id}/menus`（GET/PUT） | 角色 CRUD、分配/查询权限与菜单 |
| `/admin/permissions`（CRUD）、`/all` | 权限 CRUD（含动态鉴权规则） |
| `/admin/menus`（CRUD）、`/tree` | 菜单 CRUD、菜单树 |
| `/admin/clients`（CRUD） | OAuth 客户端 CRUD（grantTypes / redirectUris / scopes / 有效期 / 状态） |
| `/user/profile`（GET/PUT）、`/user/profile/password`（PUT） | 个人资料、修改密码（校验旧密码） |

> 管理接口分页参数统一 `pageNum`（从 1 起）+ `pageSize`；返回 `ResultBody{code,message,result}` 包装，
> 认证与 OAuth2 端点返回裸对象（TokenVO / RFC 标准格式）。

---

## 六、数据库设计（9 表）

| 表 | 说明 | 关键字段 |
| --- | --- | --- |
| `sys_user` | 用户 | username（唯一）、password（BCrypt）、status |
| `sys_role` | 角色 | role_code（如 ADMIN/USER）、role_name |
| `sys_permission` | 权限 | perm_code、type（1 目录/2 菜单/3 接口）、url、method |
| `sys_menu` | 菜单树 | parent_id、path、component、sort |
| `sys_user_role` / `sys_role_permission` / `sys_role_menu` | 多对多关联 | — |
| `oauth_client` | OAuth 客户端 | client_id（唯一）、client_secret（BCrypt）、scopes、grant_types、**redirect_uris**、access_token_validity、status |
| `oauth_approval` | 用户授权记录（同意页记忆） | **唯一键 (user_id, client_id)**、scopes（空格分隔）、create_time、update_time |

- 主键：雪花 ID（`SnowflakeIdGenerator`，Hibernate 6 `@GenericGenerator(type=...)`）；
- 初始化：`spring.sql.init`（dev `mode: always` 每次启动重建 + 种子数据；生产默认 `never`，手动执行脚本）。

---

## 七、配置说明（Nacos 配置中心，全部字面量）

本地 `application.yml` 仅保留启动引导参数，通过 Spring Cloud Alibaba 2025.x 的 ConfigData 机制显式导入共享与 dev 配置：

```yaml
spring:
  application:
    name: oauth-auth-service
  profiles:
    active: dev
  config:
    import:
      - nacos:oauth-auth-service.yml
      - nacos:oauth-auth-service-dev.yml
  cloud:
    nacos:
      config:
        server-addr: 172.16.75.105:8848
        namespace: 843357a7-a777-432e-8177-4cd4b695b5fb
        group: DEFAULT_GROUP
        refresh-enabled: true
      discovery:
        server-addr: 172.16.75.105:8848
        namespace: 843357a7-a777-432e-8177-4cd4b695b5fb
        group: DEFAULT_GROUP
        register-enabled: true
```

| Nacos data-id | 内容 |
|---|---|
| `oauth-auth-service.yml` | 9000 端口、Undertow、JPA、SQL 脚本位置、JWT、安全白名单、验证码与登录锁定 |
| `oauth-auth-service-dev.yml` | MySQL / Redis、Hikari、开发环境 SQL 初始化 |

业务配置示例：`jwt.access-expire`、`jwt.issuer`、`security.ignore.urls`、`security.captcha.enabled`、`oauth.code-expire`。
**`jwt.issuer` 重要求**：它同时是 JWT 的 `iss` claim 与 OIDC discovery 的基地址（各端点 = issuer + 固定路径），
必须填**第三方实际可达的授权中心基地址**（直连如 `http://172.16.75.105:9000`，走网关则需含路由前缀）；
代码默认 `http://localhost:9000`，仅适用于本机开发。标准 OIDC 客户端会校验 id_token 的 `iss` 与自己配置的 issuer 一致，填错会导致登录失败。
MySQL 与 Redis 均指向 `172.16.75.105`（Boot 3.x 前缀 `spring.data.redis`）；本地不再保留 `application-dev.yml`。
启动必须能访问 Nacos；`refresh-enabled: true` 只支持动态刷新已绑定属性，数据源、路由等启动期配置变更后仍需重启。

---

## 八、快速开始

### 1. 构建与启动

```bash
# 项目根目录（JDK 21）
mvn clean package -pl springboot-oauth/springboot-oauth-auth -am -DskipTests
java -jar springboot-oauth/springboot-oauth-auth/target/oauth-center.jar
# 看到 Started OAuthApplication 即成功（依赖 MySQL/Redis 可达）
```

### 2. 默认账号

| 类型 | 账号 | 密码 | 说明 |
| --- | --- | --- | --- |
| 超管 | `admin` | `admin123` | ADMIN，全部权限 |
| 普通用户 | `user` | `admin123` | USER，基础权限 |
| 演示客户端 | `demo-client` | `admin123` | 三种模式全开，scope=read,write |

### 3. 冒烟验证（curl）

```bash
# 账密登录拿双 Token
curl -X POST http://localhost:9000/auth/login \
  -H 'Content-Type: application/json' -d '{"username":"admin","password":"admin123"}'

# 客户端模式拿机器令牌（标准 RFC 响应）
curl -X POST http://localhost:9000/oauth/token -u demo-client:admin123 -d 'grant_type=client_credentials'

# JWK 公钥 / OIDC 服务元数据
curl http://localhost:9000/.well-known/jwks.json
curl http://localhost:9000/.well-known/openid-configuration

# 授权码链路（浏览器访问，体验登录页 + 授权确认页）
# http://localhost:9000/oauth/authorize?response_type=code&client_id=demo-client&redirect_uri=http%3A%2F%2F127.0.0.1%3A9100%2Flogin%2Foauth2%2Fcode%2Foauth-center&scope=read&state=test
```

完整 17 项链路验证（含 PKCE、code 重放拒绝、刷新旋转、拒绝授权、SSO 登出）已在改造时全部通过；
2026-11-29 安全加固（刷新绑定客户端、原子消费、SHA-256 黑名单、CSRF）后 13 项复验通过，含 8 路并发换码 / 6 路并发刷新均仅 1 次成功；
2026-11-29 P0（OIDC 兼容层、iss/aud、授权记忆）验证 50 项通过（含授权记忆跳同意页与跨会话持久、prompt=consent 强制弹页、
nonce 透传、userinfo 鉴权边界、无 openid 流程无 id_token 的回归），并用 Node 内置 crypto 从 jwks 取公钥完成 id_token 的 RS256 真实验签。

---

## 九、生产上线清单

1. **固定 RSA 密钥**：`jwt.rsa.private-key/public-key` 配置固定值（OpenSSL 生成见 INTEGRATION.md 第三章），否则重启后全部令牌失效；
2. **配置 `jwt.issuer`**：改为对外可达的授权中心基地址（影响 JWT `iss` 与 OIDC discovery 所有端点地址），否则第三方按 discovery 地址会访问到 `localhost`；
3. **关闭 SQL 自动初始化**：`spring.sql.init.mode: never`，手动执行 schema/data 脚本并**修改默认密码**；
4. **开启验证码**：`security.captcha.enabled: true`；
5. **HTTPS**：对外暴露务必走 TLS（授权码与 Cookie 会话明文传输有风险）；
6. **白名单收敛**：生产移除文档路径（/doc.html、/v3/api-docs/**、/swagger-ui/**）；
7. **客户端管理**：为每个外部系统单独注册客户端，redirect_uris 精确到完整回调 URL，按需最小化 grant_types 与 scopes；
8. dev 数据源/Redis 地址与凭据按环境替换（保持字面量约定，不用占位符）；
9. **Nacos 配置**：Config 与 Discovery 的 `server-addr` / `namespace` / `group` 均按环境修改；远程 dev 配置提供数据源、Redis 与 SQL 初始化，启动期配置变更后需重启。

---

## 十、设计决策与约定

- **手写 OAuth2 端点而非 Spring Authorization Server**：复用既有 RSA 双 Token + Redis 体系，避免双轨 Token 出口；协议行为对齐 RFC 6749（标准响应/错误格式、PKCE S256、state 透传）；
- **OIDC 只做 Core 子集**：已提供 discovery、id_token（含 nonce）、userinfo、RS256 + JWK，足够标准 OIDC 连接器完成登录；未实现动态注册、RP-initiated/back-channel 登出、`prompt=none`、form_post 等完整 OIDC 特性，如需金融级协议合规审计再评估切换到 spring-authorization-server（见 INTEGRATION.md 第七章）；
- **代码风格**：JDK 8 语法习惯（普通类 + getter/setter，Lombok 辅助），构造器注入，中文注释；配置一律字面量；不写测试代码，以编译 + 启动 + 实际调用验证（AGENTS.md 约定）；
- **异常处理分层**：oauth2 包局部 `@RestControllerAdvice`（`@Order` 最高优先级）输出 RFC 错误，其余接口沿用全局 `GlobalExceptionHandler` 的 ResultBody 格式。