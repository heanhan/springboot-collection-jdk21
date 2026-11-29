# redis-lettuce

spring-data-redis + Lettuce 连接池示例：自定义序列化 `RedisTemplateConfig`、静态工具封装 `RedisUtil`、SysUser 缓存读写。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| 缓存 | Redis（spring-boot-starter-data-redis + Lettuce 连接池） |
| 数据库 | MySQL 8 + Druid（缓存对照读写） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| Redis | 172.16.75.105:6379，database 1 | 密码 `abcd@123456` |
| MySQL | 172.16.75.105:3306，库 `redis_lettuce` | `root / abcd@123456` |
| Druid 监控页 | 启动后 `/redis/druid/` | `root / 123456` |

连接信息字面量写在 `src/main/resources/application-dev.yml`。

## 三、启动

```bash
mvn clean package -pl redis-lettuce -am -DskipTests
java -jar redis-lettuce/target/*.jar
# 或 IDE 直接运行 RedisLettuceApplication（org.example.redis.lettuce）
```

- 端口 **8830**，context-path **`/redis`**
- 验证：`curl http://localhost:8830/redis/test/getConnection`
- 注意：`springboot-mongodb` 默认端口同为 8830，同时启动需调整其一。

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/redis/test/getConnection` | GET | Redis 连通性检查 |
| `/redis/user/addSysUser` | POST | 新增用户（DB + 缓存写入） |
| `/redis/user/findSysUserByCondition` | POST | 条件查询（缓存优先） |

## 五、代码结构

```
org.example.redis.lettuce
├── controller        SysUserController / TestController
├── service / impl    缓存读写业务
├── config            RedisTemplateConfig（key String / value JSON 序列化）
└── utils             RedisUtil 静态工具封装
```

## 六、注意事项

- 统一返回 `ResultBody`、全局异常处理由 `springboot-starter-web` 提供。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。