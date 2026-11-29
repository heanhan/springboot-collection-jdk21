# springboot-mysql-sharding

MySQL 分库分表**示例骨架**（JPA + Druid）：结构与其余模块一致，可按需接入 ShardingSphere 等分片中间件扩展。

## 一、现状

- 已有 `Travel` 完整分层骨架：entity / dao / service / controller / dto / vo。
- **尚未提供 resources 配置与分片规则**，启动前需自行补充 `application.yml`（数据源、分片策略）。

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL | 172.16.75.105:3306（分库分表可建多个库） | `root / abcd@123456` |

## 三、接口骨架

| 接口 | 方法 | 说明 |
|---|---|---|
| `/travel/findTravelById` | POST | 按 id 查询 Travel（分片键查询示例位） |

主类：`com.example.sharding.ShardingApplication`；默认端口 8080（未配置，注意与其他模块冲突）。

## 四、扩展指引

1. 引入 `shardingsphere-jdbc`，在 `application.yml` 配置分库分表规则（字面量）。
2. 参考 [springboot-jpa](../springboot-jpa/README.md) 补齐数据源与 JPA 配置。
3. 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。