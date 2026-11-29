# OAuth Auth 授权中心 · 接入说明

本服务是基于 Spring Boot 3.5.16（JDK 21，jakarta 命名空间）的 **RBAC + OAuth2.0 授权中心**，自定义 JWT（RS256）双 Token。
本文档说明：资源服务器如何接入验签、外部系统如何以标准 OAuth2 客户端接入（授权码 + SSO / 客户端模式）、以及按需集成 spring-cloud 的方案。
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
| `/oauth/authorize/approve` | POST | 确认/拒绝授权，返回携带 code/error 的重定向 URL | 是（浏览器会话） |
| `/sso/login` | POST | SSO 表单登录（Spring Security 处理，成功后跳回原授权请求） | 否 |
| `/sso/logout` | POST | SSO 登出（销毁会话） | 否 |
| `/sso-login.html` / `/sso-consent.html` | GET | SSO 登录页 / 授权确认页（静态页） | 否 |
| `/oauth/token` | POST | 统一令牌端点（`authorization_code` / `refresh_token` / `client_credentials`） | 否（凭 client_secret） |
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

用户令牌（`tokenType=access|refresh`）：`userId`、`username`、`nickname`、`roles`、`permissions`、`tokenType`、`jti(setId)`、`sub=userId`；授权码模式签发的令牌额外携带 `client_id`、`scope`（空格分隔）。

客户端令牌（`tokenType=client`）：`clientId`、`scopes`、`tokenType`、`jti`、`sub=clientId`。

---

## 三、RSA 密钥配置

`application.yml`：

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

旧刷新令牌进黑名单并删除，返回全新双 Token（保留原 `client_id`/`scope`）。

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

### 3. 授权码换令牌（客户端后端调用）

```bash
curl -X POST "http://localhost:9000/oauth/token" \
  -u demo-client:admin123 \
  -d "grant_type=authorization_code" \
  -d "code=<回调收到的授权码>" \
  --data-urlencode "redirect_uri=http://127.0.0.1:9100/login/oauth2/code/oauth-center"
```

返回标准双 Token（含 `refresh_token` 与 `scope`）；授权码 60 秒内有效且仅能使用一次。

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

> 本中心未提供标准 OIDC discovery/userinfo 端点，需如上显式配置 authorization-uri/token-uri；
> 用户身份从 access_token 的 `userId/username/nickname/roles/permissions` claim 中解析（JWK 验签）。

### 5. 资源服务器验签

外部系统拿到 access_token 后，按第四章配置 `jwk-set-uri` 即可离线验签，与账密登录签发的令牌完全一致。

---

## 七、spring-cloud 集成

### 1. 注册中心（Nacos，已内置）

本服务已引入 `spring-cloud-starter-alibaba-nacos-discovery`（**仅注册发现，不接配置中心**），
版本随根 pom 的 spring-cloud 2025.0.0 / spring-cloud-alibaba 2025.0.0.0 BOM，与 Boot 3.5.x 对齐。
启动后以 `oauth-auth-service` 注册到 Nacos（DEFAULT_GROUP / public），供网关与其他服务发现调用：

```yaml
spring:
  cloud:
    nacos:
      discovery:
        server-addr: 172.16.75.105:8848   # 本地虚拟机 Nacos 3.x，gRPC 端口 9848
        username: nacos
        password: nacos
        register-enabled: true
```

> Nacos 3.x 服务端已移除 v1 查询 API，实例确认用管理平台（http://172.16.75.105:8080/）
> 或 `GET /nacos/v3/admin/ns/instance/list?serviceName=oauth-auth-service`。

### 2. 网关统一鉴权（Spring Cloud Gateway）

推荐模式：**网关做「验签 + 粗粒度放行」，下游资源服务做「细粒度权限」**。

- 网关引入 `spring-boot-starter-oauth2-resource-server`，配置本中心 `jwk-set-uri` 完成 RS256 验签；
- 网关只校验令牌有效性并透传 `Authorization` 头，或将解析出的 `userId/permissions` 放入自定义请求头下传；
- 各下游服务再按 `permissions` 做 `@PreAuthorize` 方法级鉴权。

细粒度 URL-权限映射已在本授权中心内以 `sys_permission(url/method/perm_code)` + `DynamicAuthorizationFilter` 落地，网关如需同款动态鉴权，可复用该规则表思路。

---

## 八、初始化与默认账号

- 建表：`src/main/resources/sql/schema.sql`
- 种子数据：`src/main/resources/sql/data.sql`
- 默认用户：`admin / admin123`（ADMIN，全部权限）、`user / admin123`（USER，基础权限）
- 默认客户端：`demo-client / admin123`（三种授权模式全开，scope=read,write，回调地址 `http://127.0.0.1:9100/login/oauth2/code/oauth-center`）

> `spring.sql.init.mode` 默认 `never`，首次初始化可临时改为 `always` 或手动执行脚本。
