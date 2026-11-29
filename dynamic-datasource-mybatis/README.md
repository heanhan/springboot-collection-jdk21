# dynamic-datasource-mybatis

MyBatis 版多租户动态数据源**示例骨架**：结构与 `dynamic-datasource-jpa` 一致，可按需扩展（当前无 Controller 业务接口）。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| ORM | MyBatis / MyBatis-Plus + Druid |
| 数据库 | MySQL 8（多租户库） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL | 172.16.75.105:3306，主库 `springboot-jpa` | `root / abcd@123456` |
| Druid 监控页 | 启动后 `/dynamic/mybatis/druid/` | `root / 123456` |

**初始化数据库**：`src/main/resources/sql/` 提供租户库脚本：
`test_sysytem.sql`（系统库）、`tenant_one.sql` / `tenant_tow.sql` / `tenant_three.sql`（三个租户库）。

## 三、启动

```bash
mvn clean package -pl dynamic-datasource-mybatis -am -DskipTests
java -jar dynamic-datasource-mybatis/target/*.jar
# 或 IDE 直接运行 DynamicMybatisApplication
```

- 端口 **8210**，context-path **`/dynamic/mybatis`**

## 四、扩展指引

完整的动态数据源 + RBAC + JWT 实现参考 [dynamic-datasource-jpa](../dynamic-datasource-jpa/README.md)：
`DynamicDataSource`（AbstractRoutingDataSource）+ 切面按租户切换的思路可直接移植到 MyBatis 体系。

## 五、注意事项

- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)：配置字面量写 resources 下 yml，禁止外置 config 文件。