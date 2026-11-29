# oauth-security-springboot-starter

下游微服务统一鉴权 starter：引入依赖 + 一段配置，即可获得 **JWK 离线验签 → 登录态校验 → 当前用户上下文** 的完整能力，业务代码不写任何 Spring Security 配置。

对接 [`springboot-oauth-auth`](../../springboot-oauth/springboot-oauth-auth/README.md) 授权中心签发的 RS256 JWT，首个接入示例为 `springboot-portal`。

## 一、能力总览

| 能力 | 说明 |
|---|---|
| JWK 离线验签 | `NimbusJwtDecoder` 从授权中心 `/.well-known/jwks.json` 拉取并缓存 RS256 公钥，本地验签，不逐请求回源 |
| 令牌校验链 | 有效期（`JwtValidators.createDefault()`）→ `tokenType=access`（拒绝 refresh / client 令牌）→ Redis 登录态存在性（可选） |
| Redis 登录态校验 | 校验 `oauth:access:{userId}:{jti}` 是否存在，与授权中心踢人 / 退出 / 黑名单机制联动；容器有 `StringRedisTemplate` 且开关打开时才装配 |
| 当前用户上下文 | `UserContextHolder`（ThreadLocal，请求结束自动清理）+ `@CurrentUser` Controller 参数注入 |
| 统一错误输出 | 401 / 403 均输出 `ResultBody` JSON（含资源服务器的令牌无效场景） |
| 方法级权限 | 自动 `@EnableMethodSecurity`，可直接使用 `@PreAuthorize("hasRole('ADMIN')")` / `hasAuthority('perm_code')` |
| 可配置公开路径 | `oauth.security.ignore-urls`（Ant 风格白名单） |
| 整体开关 | `oauth.security.enabled=false` 时整条安全链不装配 |

## 二、接入三步

### 1. 加依赖（版本由根 pom 管理，不写 version）

```xml
<dependency>
    <groupId>com.example.oauth.security.starter</groupId>
    <artifactId>oauth-security-springboot-starter</artifactId>
</dependency>
```

> 不要再自行引入 `spring-boot-starter-security` / `spring-boot-starter-oauth2-resource-server`，starter 已传递提供。

### 2. 配置 `oauth.security`（字面量，禁 `${...}` 占位符）

```yaml
oauth:
  security:
    enabled: true
    jwk-uri: http://localhost:9000/.well-known/jwks.json
    redis-check-enabled: true          # 需服务自身已配置 spring.data.redis（与授权中心同一 Redis）
    ignore-urls:
      - /api/auth/login
      - /api/auth/refresh
      - /actuator/health/**
      - /v3/api-docs/**
      - /swagger-ui/**
      - /doc.html
```

### 3. 业务代码取当前用户

```java
// 方式一：任意层（Service / 工具类）静态获取
OAuthUser user = UserContextHolder.getRequired();   // 未登录抛 BizException(UNAUTHORIZED)
OAuthUser nullable = UserContextHolder.get();       // 可空版本

// 方式二：Controller 参数注入
@GetMapping("/current")
public ResultBody<OAuthUser> current(@CurrentUser OAuthUser user) {
    return ResultBody.success(user);
}

// 角色 / 权限判断
user.hasRole("ADMIN");
user.hasPermission("sys:user:list");
```

`OAuthUser` 字段：`userId / username / nickname / roles / permissions / clientId / scope / tokenType / jti`（授权码模式令牌才有 clientId / scope）。

## 三、配置项

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `oauth.security.enabled` | `true` | `false` 时整条安全链与参数解析器不装配（服务完全放开，仅限本地调试） |
| `oauth.security.jwk-uri` | 无（必填） | 授权中心 JWK 公钥端点 |
| `oauth.security.ignore-urls` | 空 | 公开路径白名单（Ant 风格），其余请求一律需认证 |
| `oauth.security.redis-check-enabled` | `true` | Redis 登录态二次校验；容器无 `StringRedisTemplate` 时自动跳过 |

## 四、两种部署形态

```
有网关：客户端 → springboot-gateway（gateway.auth 验签 + 白名单 + 剥离伪造 X-User-* 头）
                → 下游服务（本 starter 自行 JWK 验签 → OAuthUser）
无网关：客户端 → 下游服务（本 starter 自行 JWK 验签，直接基于授权中心公钥）
```

- **本 starter 不信任任何网关下传的用户头**，身份一律以 JWT 验签结果为准，因此两种形态均可工作、行为一致；
- 网关附加的 `X-User-Id` / `X-Username` 头仅供日志排查，且网关会无条件剥离客户端伪造的同名头；
- 网关侧配置见 `springboot-gateway` 的 `gateway.auth` 块（enabled / jwk-uri / ignore-paths），职责划分与白名单约定见 [INTEGRATION.md 第七章](../../springboot-oauth/springboot-oauth-auth/INTEGRATION.md)。

## 五、实现要点（维护者视角）

- 自动装配入口：`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` → `OAuthSecurityAutoConfiguration`（仅 Servlet Web 应用生效）。
- `UserContextFilter` 在过滤链内以私有方法 `new`，**不声明 `@Bean`**——Boot 会把 Filter 类型 Bean 再注册到 Servlet 容器造成双执行（既有踩坑约束）。
- `OAuthUserJwtConverter` 把 claims 转为 `OAuthUser` principal + authorities（角色加 `ROLE_` 前缀，权限码原样），供 `hasRole` / `hasAuthority` 使用。
- `OAuthTokenRedisValidator` 仅当容器存在 `StringRedisTemplate` 且 `redis-check-enabled=true` 时加入校验链。
- 令牌无效 / 缺失的 401 响应由 `oauth2ResourceServer.authenticationEntryPoint` 统一接管（覆盖资源服务器默认的空 body 入口点）。