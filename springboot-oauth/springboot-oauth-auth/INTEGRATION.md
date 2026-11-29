# OAuth Auth 授权中心 · 接入说明

本服务是基于 Spring Boot 3.5.16（JDK 21，jakarta 命名空间）的 **RBAC + OAuth2.0 授权中心**，自定义 JWT（RS256）双 Token。
本文档说明：资源服务器如何接入验签、外部系统如何以标准 OAuth2 客户端或标准 OIDC（discovery / id_token / userinfo）接入（授权码 + SSO / 客户端模式）、以及按需集成 spring-cloud 的方案。
模块架构、端点清单、配置与启动说明见 [模块 README](README.md)。

---

## 一、架构要点（路线 B）

- 已移除 `@EnableAuthorizationServer`（`spring-security-oauth2` 已 EOL），**统一以自定义 `TokenService` 为唯一 Token 出口**，消除双轨；授权码/刷新/客户端三种 grant_type 由手写标准端点实现（RFC 6749）。
- Access/Refresh 双 Token 使用 **RS256 非对称签名**（RSA 2048）：授权中心持私钥签发，资源服务器持公钥验签。
- 公钥通过 **JWK 端点**对外暴露，资源服务器可离线验签，无需回调授权中心。
- 授权落地：基于 `sys_permission` 的 `url + method -> perm_code` 规则，由 `DynamicAuthorizationFilter` 动态比对。
- **双 Security 过滤链**：Chain 1（Session + formLogin）接管 `/oauth/authorize`、`/sso/**` 与 SSO 静态页，支撑浏览器单点登录；Chain 2（默认 STATELESS）沿用 JWT 双 Token + 动态 URL 鉴权。

---

## 二、对外端点

| 端点 | 方法 | 说明 | 是否需认证 |
| --- | --- | --- | --- |
| `/auth/login` | POST | 用户名密码登录（JSON），返回双 Token | 否 |
| `/auth/refresh` | POST | 刷新 Token（滑动续期） | 否 |
| `/auth/logout` | POST | 登出（Token 加入黑名单） | 否 |
| `/auth/current` | GET | 当前用户信息 | 是 |
| `/oauth/authorize` | GET | 授权码入口（浏览器 SSO，未登录引导到登录页） | 是（浏览器会话） |
| `/oauth/authorize/info` | GET | 授权确认页渲染信息 | 是（浏览器会话） |
| `/oauth/authorize/approve` | POST | 确认/拒绝授权，返回携带 code/error 的重定向 URL | 是（浏览器会话 + CSRF 令牌） |
| `/sso/login` | POST | SSO 表单登录（Spring Security 处理，成功后跳回原授权请求） | 否（需 CSRF 令牌） |
| `/sso/logout` | POST | SSO 登出（销毁会话） | 否（需 CSRF 令牌） |
| `/sso-login.html` / `/sso-consent.html` | GET | SSO 登录页 / 授权确认页（静态页） | 否 |
| `/oauth/token` | POST | 统一令牌端点（`authorization_code` / `refresh_token` / `client_credentials`） | 否（凭 client_secret） |
| `/.well-known/openid-configuration` | GET | OIDC Discovery（服务元数据，见第七章） | 否 |
| `/userinfo` | GET | OIDC UserInfo（标准声明 + roles/permissions，见第七章） | 是（Bearer access token） |
| `/oauth/token_key` | GET | JWK 公钥集合（供资源服务器验签） | 否 |
| `/.well-known/jwks.json` | GET | 同上（标准路径别名） | 否 |
| `/admin/users/**` | * | 用户管理 CRUD + 分配角色 | 是（需权限） |
| `/admin/roles/**` | * | 角色管理 CRUD + 分配权限/菜单 | 是（需权限） |
| `/admin/permissions/**` | * | 权限管理 CRUD | 是（需权限） |
| `/admin/menus/**` | * | 菜单管理 CRUD（树形） | 是（需权限） |
| `/admin/clients/**` | * | OAuth 客户端管理 CRUD | 是（需权限） |

### JWK 响应示例

```json
{
  "keys": [
    {
      "kty": "RSA",
      "use": "sig",
      "alg": "RS256",
      "kid": "oauth-auth-rsa-key",
      "n": "<Base64URL 模数>",
      "e": "<Base64URL 指数>"
    }
  ]
}
```

### JWT Claims 说明

所有令牌统一含 `iss`（= `jwt.issuer`）。用户令牌（`tokenType=access|refresh`）：`userId`、`username`、`nickname`、`roles`、`permissions`、`tokenType`、`jti(setId)`、`sub=userId`；授权码模式签发的令牌额外携带 `client_id`、`aud`（=client_id）、`scope`（空格分隔，刷新时保留）。

客户端令牌（`tokenType=client`）：`clientId`、`scopes`、`tokenType`、`jti`、`sub=clientId`、`aud`。

ID Token（`tokenType=id`，仅 scope 含 openid 时签发）：`iss`、`sub`（=userId 字符串）、`aud`/`azp`（=client_id）、`nonce`、`name`、`preferred_username`、`scope`、`exp/iat`，RS256 签名且 header 带 `kid`（见第七章）。

---

## 三、RSA 密钥配置

Nacos 配置 `oauth-auth-service.yml`：

```yaml
jwt:
  key-id: oauth-auth-rsa-key
  rsa:
    private-key:   # Base64(PKCS#8) 私钥；留空则启动自动生成（仅开发，重启失效）
    public-key:    # Base64(X.509) 公钥
  access-expire: 1800     # Access Token 30 分钟
  refresh-expire: 604800  # Refresh Token 7 天

oauth:
  code-expire: 60         # 授权码有效期（秒），一次性使用
```

> **生产环境务必配置固定密钥**，否则重启后旧令牌全部失效、JWK 变更。
> 生成方式（OpenSSL）：
> ```bash
> openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
> openssl pkcs8 -topk8 -nocrypt -in private.pem -out private_pkcs8.pem
> openssl rsa -in private.pem -pubout -out public.pem
> # 去掉 PEM 头尾与换行后即为 Base64 字符串，分别填入 private-key / public-key
> ```

---

## 四、资源服务器接入（RS256 离线验签）

资源服务器无需依赖本服务源码，只需按标准 JWT + JWK 验签。以 Spring Boot 3.5 + Spring Security Resource Server 为例：

### 1. 依赖

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
```

### 2. 配置 JWK 地址

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: http://oauth-auth-service:9000/oauth/token_key
```

### 3. 权限映射（把 JWT 中 permissions 映射为 authorities）

```java
@Bean
public JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter delegate = new JwtGrantedAuthoritiesConverter();
    delegate.setAuthoritiesClaimName("permissions"); // 使用本中心的 permissions 声明
    delegate.setAuthorityPrefix("");                 // permCode 直接作为 authority
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(delegate);
    return converter;
}

@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
        .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtAuthenticationConverter())));
    return http.build();
}
```

之后即可在接口上使用 `@PreAuthorize("hasAuthority('user:list')")` 做方法级鉴权。

> 若资源服务器不使用 Spring Security，也可用任意 JWT 库拉取 JWK（按 `kid` 匹配 `n/e` 构造 RSA 公钥）本地验签。

---

## 五、统一令牌端点 /oauth/token

多客户端通过 **JDBC 存储**（`oauth_client` 表）管理，支持三种 grant_type，客户端认证支持 HTTP Basic 头与表单参数两种方式（Basic 优先）。
响应统一为 RFC 6749 标准格式，错误为 `{error, error_description}`。

### 1. 客户端令牌（client_credentials，M2M）

```bash
curl -X POST "http://localhost:9000/oauth/token" \
  -u demo-client:admin123 \
  -d "grant_type=client_credentials"
```

返回：

```json
{
  "access_token": "<RS256 JWT>",
  "token_type": "Bearer",
  "expires_in": 3600,
  "scope": "read write"
}
```

该令牌同样由 RS256 私钥签名，资源服务器用同一 JWK 验签即可。

### 2. 刷新令牌（refresh_token，旋转续期）

```bash
curl -X POST "http://localhost:9000/oauth/token" \
  -u demo-client:admin123 \
  -d "grant_type=refresh_token" \
  --data-urlencode "refresh_token=<刷新令牌>"
```

旧刷新令牌进黑名单并原子删除（并发重放只有一个请求成功），返回全新双 Token（保留原 `client_id`/`scope`）。
**刷新令牌绑定客户端**：令牌中的 `client_id` 必须等于当前认证客户端，否则返回 `invalid_grant`「刷新令牌与客户端不匹配」；门户登录签发的令牌没有 `client_id`，同样不能经此端点刷新（请走 `/auth/refresh`）。

### 3. 管理客户端

通过 `/admin/clients/**`（需 `sys:client:*` 权限）进行客户端的增删改查。新增时 `clientSecret` 传明文，服务端 BCrypt 加密存储；
`grantTypes` 逗号分隔（`authorization_code,refresh_token,client_credentials`），`redirectUris` 逗号分隔（授权码模式回调地址，精确匹配）。

---

## 六、授权码模式 + SSO（外部系统接入）

外部系统作为标准 OAuth2 客户端接入，用户在授权中心登录一次后，多个客户端共享会话（单点登录）。

### 时序

```
浏览器            外部系统（客户端）           授权中心
  │  访问受保护页面    │                          │
  │───────────────▶│ 302 /oauth/authorize      │
  │──────────────────────────────────────▶│ 未登录 → 302 /sso-login.html
  │  提交账号密码 POST /sso/login ─────────────────────▶│ 建会话，跳回 authorize
  │──────────────────────────────────────▶│ 302 /sso-consent.html（授权确认页）
  │  同意授权 POST /oauth/authorize/approve ───────────▶│ 生成一次性 code（Redis，60s）
  │◀─ redirectUrl: {redirect_uri}?code=xx&state=xx ─────│
  │───────────────▶│ 后端 POST /oauth/token     │
  │                │──────────────────────▶│ 验 code/redirect_uri/PKCE → 双 Token
  │                │◀─────────────────────│ {access_token, refresh_token, ...}
  │                │ 用 JWK 验签 access_token，建立本地会话 │
```

已登录用户再访问其他客户端的 authorize 时直接复用会话，无需重复输密码（SSO）。

首次授权会弹授权确认页；用户同意后记入 `oauth_approval`（按用户+客户端），**后续同范围授权直接发码回跳，不再弹确认页**（授权记忆，跨会话持久）；需要强制确认时传 `prompt=consent`。

### 1. 注册客户端

由超管通过 `/admin/clients` 新增（或使用种子客户端 `demo-client / admin123`），`grantTypes` 需包含 `authorization_code`，`redirectUris` 填写客户端回调地址。

### 2. 引导用户授权

```
http://localhost:9000/oauth/authorize?response_type=code
  &client_id=demo-client
  &redirect_uri=http%3A%2F%2F127.0.0.1%3A9100%2Flogin%2Foauth2%2Fcode%2Foauth-center
  &scope=read
  &state=随机串
```

可选 PKCE：追加 `code_challenge=<S256 挑战值>&code_challenge_method=S256`，换令牌时携带 `code_verifier`。
OIDC：追加 `scope=... openid`（`openid/profile/email` 无需客户端注册）与 `nonce=<随机串>`，换令牌时响应额外返回 `id_token`（详见第七章）。

> **CSRF 防护**：授权码链路开启 CSRF，`POST /sso/login`、`POST /oauth/authorize/approve`、`POST /sso/logout` 必须携带 CSRF 令牌，否则 403。
> 令牌由服务端写入 `XSRF-TOKEN` Cookie（非 HttpOnly），页面脚本读取后以 `X-XSRF-TOKEN` 请求头（同意页）或 `_csrf` 表单参数（登录页）带回；
> 登录成功后令牌会重新生成，同意页加载时读到的即为新值。用 curl 模拟浏览器流程时需带 Cookie jar（`-c/-b`），并在登录后的下一个 GET 之后重新读取该 Cookie。

### 3. 授权码换令牌（客户端后端调用）

```bash
curl -X POST "http://localhost:9000/oauth/token" \
  -u demo-client:admin123 \
  -d "grant_type=authorization_code" \
  -d "code=<回调收到的授权码>" \
  --data-urlencode "redirect_uri=http://127.0.0.1:9100/login/oauth2/code/oauth-center"
```

返回标准双 Token（含 `refresh_token` 与 `scope`）；授权码 60 秒内有效且仅能使用一次（原子消费：并发重放只有一个请求成功，其余 `invalid_grant`）。

### 4. Spring Boot 3.x 客户端配置示例

外部系统引入 `spring-boot-starter-oauth2-client` 后：

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          oauth-center:
            client-id: demo-client
            client-secret: admin123
            authorization-grant-type: authorization_code
            redirect-uri: "{baseUrl}/login/oauth2/code/{registrationId}"
            scope: read
        provider:
          oauth-center:
            authorization-uri: http://localhost:9000/oauth/authorize
            token-uri: http://localhost:9000/oauth/token
```

> 上例为**显式端点**配置（纯 OAuth2，不校验 id_token）；用户身份可从 access_token 的 `userId/username/nickname/roles/permissions` claim 解析（JWK 验签）。
> 若需标准 OIDC（自动 discovery + id_token 验签），改用 `issuer-uri`，见第七章。

### 5. 资源服务器验签

外部系统拿到 access_token 后，按第四章配置 `jwk-set-uri` 即可离线验签，与账密登录签发的令牌完全一致。

---

## 七、OIDC 标准接入（discovery / id_token / userinfo）

本中心提供 **OIDC Core 的授权码子集**，适用于只需“用统一账号登录 + 拿到用户身份”的第三方系统（包括只提供 OIDC 连接器的商业软件）。

### 1. 能力范围

| 项 | 支持情况 |
| --- | --- |
| Discovery | `GET /.well-known/openid-configuration`（公开，无需令牌） |
| 流程 | 仅 `response_type=code`（授权码），支持 PKCE S256 |
| ID Token | scope 含 `openid` 时签发；RS256 + `kid`，含 `nonce/azp/aud` |
| UserInfo | `GET /userinfo`（Bearer access token） |
| 客户端认证 | `client_secret_basic`、`client_secret_post`（**不支持无密钥的 public client**） |
| 未实现 | 动态注册、RP-initiated logout、back-channel logout、`prompt=none`、`form_post`、`hybrid/implicit` 流程 |

### 2. Discovery

```bash
curl http://localhost:9000/.well-known/openid-configuration
```

返回字段包含 `issuer`、`authorization_endpoint`、`token_endpoint`、`userinfo_endpoint`、`jwks_uri`、
`response_types_supported=["code"]`、`id_token_signing_alg_values_supported=["RS256"]`、
`token_endpoint_auth_methods_supported`、`grant_types_supported`、`code_challenge_methods_supported=["S256"]`、
`scopes_supported`、`claims_supported`。

> 各端点地址均为 **`jwt.issuer` + 固定路径**，所以上线前必须把 `jwt.issuer` 改为第三方实际可达的基地址（代码默认 `http://localhost:9000`）。
> 经网关访问时，issuer 需含网关到本服务的路由前缀，否则 discovery 给出的地址不可达。

### 3. ID Token claims

| claim | 值 |
| --- | --- |
| `iss` | = `jwt.issuer`（客户端应校验） |
| `sub` | 用户 ID 字符串（与 access_token 的 `userId`、userinfo 的 `sub` 一致） |
| `aud` / `azp` | client_id |
| `nonce` | 授权请求中传入的值（刷新下发的 id_token 不含） |
| `name` / `preferred_username` | 昵称 / 登录名 |
| `scope` / `exp` / `iat` | 授权范围 / 过期与签发时间（有效期 = access-expire） |

验签：用 `jwks_uri`（`/.well-known/jwks.json`）的公钥按 `kid` 验 RS256，本中心 RSA 密钥轮换后 kid 不变（`oauth-auth-rsa-key`）。

### 4. UserInfo

```bash
curl -H "Authorization: Bearer <access_token>" http://localhost:9000/userinfo
# {"sub":"1001","preferred_username":"admin","name":"超级管理员","nickname":...,
#  "picture":...,"email":...,"phone":...,"roles":["ADMIN"],"permissions":[...]}
```

仅接受 `tokenType=access` 的访问令牌（refresh_token / id_token 均 401），并同时受 Redis 登录态校验（登出/踢人后失效）。

### 5. Spring Boot 3.x 标准 OIDC 客户端（自动 discovery）

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          oauth-center:
            client-id: demo-client
            client-secret: admin123
            authorization-grant-type: authorization_code
            redirect-uri: "{baseUrl}/login/oauth2/code/{registrationId}"
            scope: openid,read          # openid 触发 id_token 签发，无需在客户端注册范围
        provider:
          oauth-center:
            issuer-uri: http://localhost:9000   # 拉取 /.well-known/openid-configuration 自动填充端点
```

此时 Spring Security 会自动校验 id_token 的签名、`iss`、`aud`、`nonce`，并用 `sub` 作为 principal 名称（`OidcUser`）。
用 `OidcUser` 可拿到 id_token 全部 claim；若需完整角色/权限，用 access_token 调 `/userinfo`。

### 6. 商业软件 OIDC 连接器填写参考

| 配置项 | 值 |
| --- | --- |
| Issuer / Discovery URL | `http://<授权中心地址>:9000`（部分软件会自动拼 `/.well-known/openid-configuration`） |
| Authorization endpoint | `<issuer>/oauth/authorize` |
| Token endpoint | `<issuer>/oauth/token` |
| UserInfo endpoint | `<issuer>/userinfo` |
| JWKs / 公钥 endpoint | `<issuer>/.well-known/jwks.json`（算法 RS256） |
| Client ID / Secret | 在本中心 `/admin/clients` 注册（必须为 confidential client） |
| Scope | `openid`（按需加 `read`/`write` 等已注册业务 scope） |
| 用户名/邮箱 claim | `preferred_username`（登录名）/ `name`（昵称）/ `email` |

注意：若对方强制 `response_type=id_token`（implicit）或要求公钥端点返 `x5c`，本中心不支持；
如对方回调地址与注册值不一致会直接 `invalid_request`（精确匹配）。

---

## 八、spring-cloud 集成

### 1. 注册中心与配置中心（Nacos，已内置）

本服务已引入 `spring-cloud-starter-alibaba-nacos-discovery` 与 `spring-cloud-starter-alibaba-nacos-config`，
版本随根 pom 的 spring-cloud 2025.0.0 / spring-cloud-alibaba 2025.0.0.0 BOM，与 Boot 3.5.x 对齐。
本地引导配置将 Config 与 Discovery 都指向命名空间 `springboot-jdk21`
（`843357a7-a777-432e-8177-4cd4b695b5fb`）和 `DEFAULT_GROUP`：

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

`oauth-auth-service.yml` 保存共享业务配置，`oauth-auth-service-dev.yml` 保存 MySQL / Redis 与 dev SQL 初始化配置。
data-id 显式写死，不使用 `${...}` 占位符，也不使用已废弃的 `bootstrap.yml`；远程修改后，启动期绑定配置需重启。

> Nacos 3.x 服务端已移除 v1 查询 API，实例确认用管理平台（http://172.16.75.105:8080/）
> 或 `GET /nacos/v3/admin/ns/instance/list?serviceName=oauth-auth-service&namespaceId=843357a7-a777-432e-8177-4cd4b695b5fb`。

### 2. 网关统一鉴权 + 下游 starter（已落地）

模式：**网关做「验签 + 粗粒度放行」，下游服务用公共 starter 自行验签取用户**，两侧均可配置开关，有/无网关两种形态均可工作。

```
有网关：客户端 → springboot-gateway（AuthGlobalFilter：白名单 + 剥离伪造用户头 + JWK 验签）
                → 下游服务（oauth-security-springboot-starter：JWK 验签 + Redis 登录态校验 → OAuthUser）
无网关：客户端 → 下游服务（starter 直接基于本中心公钥验签）
```

**网关侧（springboot-gateway，`gateway.auth` 配置块）**：

- `AuthGlobalFilter` 用 `NimbusReactiveJwtDecoder` 基于本中心 `jwk-uri` 做 RS256 离线验签 + `tokenType=access` 校验，失败直接 401 JSON，不进入路由；
- **无条件剥离客户端传入的 `X-User-Id` / `X-Username` 头**（防伪造）；验签通过后透传 `Authorization` 并附加该两个信息头（仅日志用途，下游不信任）；
- `gateway.auth.enabled=false` 时退化为纯路由（仍剥离伪造头），鉴权完全交给下游 starter；
- 网关不做细粒度 URL 权限：粗粒度验签放行，细粒度由本中心动态鉴权与下游可选 `@PreAuthorize` 承担。

**网关白名单约定（`gateway.auth.ignore-paths`，Ant 风格）**：

- 本中心公开端点：`/auth/login|register|captcha|form-login|refresh|logout`、`/oauth/token`、`/oauth/token_key`、`/.well-known/**`；
- **SSO 浏览器链路必须白名单**：`/oauth/authorize/**`、`/sso/**`、`/sso-login.html`、`/sso-consent.html`（无 JWT，走会话 Cookie）；
- 下游服务自身的公开端点（如 `/portal/api/auth/login|refresh|logout|captcha`、`/portal/api/sso/exchange`）与 `/actuator/**`。

**下游侧（公共 starter）**：引入 `oauth-security-springboot-starter` + 配置 `oauth.security.jwk-uri`，业务代码只通过 `UserContextHolder.get()` / `@CurrentUser OAuthUser user` 取当前用户，不写任何 Security 配置；`redis-check-enabled=true` 时校验 `oauth:access:{userId}:{jti}` 存在性，与本中心踢人/退出机制联动。接入三步与配置项表见 [starter README](../../springboot-common-starter/oauth-security-springboot-starter/README.md)，首个接入示例为 `springboot-portal`。

细粒度 URL-权限映射已在本授权中心内以 `sys_permission(url/method/perm_code)` + `DynamicAuthorizationFilter` 落地，网关如需同款动态鉴权，可复用该规则表思路。

---

## 九、初始化与默认账号

- 建表：`src/main/resources/sql/schema.sql`
- 种子数据：`src/main/resources/sql/data.sql`
- 默认用户：`admin / admin123`（ADMIN，全部权限）、`user / admin123`（USER，基础权限）
- 默认客户端：`demo-client / admin123`（三种授权模式全开，scope=read,write，回调地址 `http://127.0.0.1:9100/login/oauth2/code/oauth-center`）
- 授权记录表：`oauth_approval`（同意页记忆），清空该表即可让全部用户重新弹确认页

> `spring.sql.init.mode` 默认 `never`，首次初始化可临时改为 `always` 或手动执行脚本。
