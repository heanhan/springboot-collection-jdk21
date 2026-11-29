# springboot-oauth

OAuth2 统一登录鉴权授权中心专题聚合。

## 子模块与文档

| 模块 | 端口 | 文档 |
|---|---|---|
| springboot-oauth-auth | 9000 | [模块 README](springboot-oauth-auth/README.md)（架构/接口/账号/从零上手）、[INTEGRATION.md](springboot-oauth-auth/INTEGRATION.md)（外部系统接入：OAuth2 客户端、JWK 验签、网关统一鉴权） |

管理前端 `admin-web`（Vue 3 + Element Plus）**已迁出本仓库**，独立维护于
`/Users/zhaojh/FrontProjects/admin-web`，新人使用指南与默认账号见该目录 README.md。

## 默认账号速查

| 类型 | 账号 | 密码 |
|---|---|---|
| 超管 | `admin` | `admin123` |
| 普通用户 | `user` | `admin123` |
| 演示 OAuth2 客户端 | `demo-client` | `admin123` |

## 生态联动

- `springboot-gateway`：经网关统一鉴权（`gateway.auth`）路由 `/auth/**`、`/oauth/**`。
- `springboot-portal`：登录代理 + SSO 票据，接入 `oauth-security-springboot-starter` 验签取用户。
- 下游微服务接入：[oauth-security-springboot-starter](../springboot-common-starter/oauth-security-springboot-starter/README.md)。