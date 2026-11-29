# springboot-redisson

Redisson 3.27.0 分布式锁示例：锁下订单创建 + 库存扣减，防止超卖。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| 分布式锁 | Redisson 3.27.0 |
| 数据库 | MySQL 8（订单 / 库存表） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| Redis | 172.16.75.105:6379 | 密码 `abcd@123456` |
| MySQL | 172.16.75.105:3306，库 `springboot-redission` | `root / abcd@123456` |
| Druid 监控页 | 启动后 `/redission/druid/` | `root / 123456` |

**初始化数据库**：执行 `src/main/resources/sql/t_order.sql`、`t_storage.sql`。

## 三、启动

```bash
mvn clean package -pl springboot-redisson -am -DskipTests
java -jar springboot-redisson/target/*.jar
# 或 IDE 直接运行 RedissionApplication
```

- 端口 **8440**，context-path **`/redission`**

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/redission/api/countAccount` | POST | 账户计数（锁保护） |
| `/redission/api/reduceStockByRedisson` | POST | Redisson 分布式锁下创建订单 + 扣减库存 |

```bash
# 并发压测对比超卖：加锁接口 vs 无锁实现
curl -X POST http://localhost:8440/redission/api/reduceStockByRedisson \
  -H 'Content-Type: application/json' -d '{"productId":1,"count":1}'
```

## 五、代码结构

```
com.example.redission
├── controller        RedissionController
├── service           ReduceService（Order/Storage 锁下扣减）
└── config            Redisson 客户端配置
```

## 六、注意事项

- 请求体字段以 `RedissionController` 入参 VO 为准。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。