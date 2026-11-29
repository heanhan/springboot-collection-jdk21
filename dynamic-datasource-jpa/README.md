# dynamic-datasource-jpa

多租户动态数据源 + RBAC + JWT 双 Token 的**最完整单体示例**：租户生命周期管理、数据源热切换、集群一致性广播、Redis 令牌存储。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| ORM | Spring Data JPA + Flyway（系统库自动迁移） |
| 动态数据源 | `DynamicDataSource`（AbstractRoutingDataSource）+ `DataSourceAspect` 按租户切换 |
| 安全 | Spring Security + JWT 双 Token（access/refresh），`TokenStore` 内存 / Redis 双实现，refresh 防重放 |
| 鉴权 | RBAC 动态鉴权 `RbacAuthorizationManager` |
| 集群 | 数据源变更 Redis pub/sub 广播（`DataSourceChangePublisher/Listener`） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL（系统库） | 172.16.75.105:3306，库 `springboot-jpa` | `root / abcd@123456` |
| MySQL（租户供给） | 172.16.75.105:3306（provisioner 自动建租户库/用户） | `root / abcd@123456` |
| Redis | 172.16.75.105:6379，database 1 | 密码 `abcd@123456` |

配置字面量写在 resources 下 `application.yml`（JWT secret、provisioner）与 `application-dev.yml`（主库/Druid/Redis）。
系统表由 **Flyway 自动创建**（`db/migration/system/V1、V2`），无需手动执行脚本。

## 三、默认账号

| 账号 | 密码 | 角色 | 说明 |
|---|---|---|---|
| `admin` | `123456` | ROLE_PLATFORM_ADMIN | 平台超管（Flyway V2 种子，BCrypt 存储），管理全部租户/数据源/用户/角色 |

租户管理员（ROLE_TENANT_ADMIN）随租户创建自动生成；JWT secret 为本地开发字面量，生产必须更换。

## 四、启动

```bash
mvn clean package -pl dynamic-datasource-jpa -am -DskipTests
java -jar dynamic-datasource-jpa/target/dynamic-datasource-jpa-1.0.jar
# 或 IDE 直接运行 DynamicJpaApplication
```

- 端口 **8200**，context-path **`/dynamic/jpa`**
- 验证：`curl http://localhost:8200/dynamic/jpa/actuator/health` → `{"status":"UP"}`

## 五、主要接口

| 接口组 | 前缀 | 说明 |
|---|---|---|
| 认证 | `/dynamic/jpa/api/login`、`/api/refresh`、`/api/logout` | 账密登录换双 Token，Refresh Token 走 HttpOnly Cookie |
| 租户管理 | `/dynamic/jpa/api/tenants` | 创建 / 续期 / 销毁 / 供给任务重试 |
| 租户数据源 | `/dynamic/jpa/api/tenants/{tenantId}/datasource` | 数据源注册 / 健康检查 / 指标 |
| 用户 / 角色 | `/dynamic/jpa/api`、`/api/roles` | RBAC 管理 |
| 权限节点 | `/dynamic/jpa/api/auth-nodes` | URL-权限映射 |
| 租户业务示例 | `/dynamic/jpa/api/test` | 验证按租户路由数据源 |

```bash
# 登录拿双 Token（admin / 123456）
curl -X POST http://localhost:8200/dynamic/jpa/api/login \
  -H 'Content-Type: application/json' -d '{"username":"admin","password":"123456"}'
```

> 接口文档见启动后 `/dynamic/jpa/doc.html`。

## 六、代码结构

```
com.example.dynamic.jpa
├── system            平台侧：租户/数据源/用户/角色/权限（controller/service/repository）
├── tenant            租户侧：动态数据源路由、业务示例
├── security          JWT 双 Token、TokenStore（memory/redis）、RbacAuthorizationManager
└── config            Flyway、Redis pub/sub、Actuator 健康组
```

## 七、注意事项

- `app.token.store: redis`（可切 memory）；`app.datasource.crypto.enabled: false`（凭据加密可选）。
- 租户供给 `create-user: true` 会用 provisioner 账号在 MySQL 上建租户库与用户。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)：禁止外置 config 配置文件，配置直接写 resources 下 yml。