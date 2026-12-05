# springboot-mybatis-plus

这是一个面向新手的 **Spring Boot 3.5.16 + MyBatis-Plus 3.5.7 学习教程模块**。

模块从最初的 `User` 单表 CRUD 起步，逐步扩展到分页、条件构造器、XML 动态 SQL、自动填充、逻辑删除、枚举入库、JSON TypeHandler、批量插入、乐观锁、条件更新、Active Record、自定义 SQL 注入器、多租户、动态表名、RBAC 多对多、主从表事务等常见场景。

> 学习建议：先执行 SQL 脚本，再启动应用，访问 `/tutorial/check` 和 `/tutorial/init`，然后按下面的“学习路径”逐个接口试。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16，JDK 21 |
| ORM | MyBatis-Plus 3.5.7，`mybatis-plus-spring-boot3-starter` |
| 连接池 | Druid 1.2.28，`druid-spring-boot-3-starter`，开启 stat/wall/slf4j |
| 数据库 | MySQL 8 |
| 接口文档 | Knife4j / OpenAPI 3 |

## 二、环境准备

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL | `localhost:3306`，库 `springboot-mybatis` | `root / abcd@123456` |
| Druid 监控页 | `/api/dev/druid/` | `root / 123456` |

如果本地没有 MySQL，可以把 `application-dev.yml` 里的 datasource url 改成本机可用数据库；但生产凭据不要提交到仓库。

## 三、初始化数据库

模块已提供完整建表脚本，`application-dev.yml` 连接的是 `172.16.75.105:3306`，脚本在仓库根目录执行：

```bash
mysql -h 172.16.75.105 -P 3306 -uroot -p -e "CREATE DATABASE IF NOT EXISTS springboot-mybatis DEFAULT CHARSET utf8mb4;"
mysql -h 172.16.75.105 -P 3306 -uroot -p springboot-mybatis < springboot-mybatis-plus/src/main/resources/db/mp-schema.sql
```

建表脚本只建表不插数据，执行完启动应用后再调用 `POST /api/dev/tutorial/init` 生成演示数据。
只建库不建表时，接口会返回 `Table 'springboot-mybatis.mp_xxx' doesn't exist`，`GET /api/dev/tutorial/check` 仍显示 `connected: true`——连通性检查只看数据源，不看表结构。

脚本包含：

| 表 | 用途 |
|---|---|
| `user` | 入门示例，保留原接口 |
| `mp_dept` | 部门树、XML 聚合统计 |
| `mp_employee` | 枚举、JSON、乐观锁、RBAC |
| `mp_role` | 角色 |
| `mp_employee_role` | 员工角色中间表 |
| `mp_article` | Active Record、枚举、状态流转 |
| `mp_product` | 库存扣减、低库存分页、批量插入 |
| `mp_order` / `mp_order_item` | 主从表事务、订单详情 |
| `mp_tenant_account` | 多租户插件 |
| `mp_operation_log` / `mp_operation_log_202612` | 动态表名插件 |

## 四、启动

```bash
mvn clean package -pl springboot-mybatis-plus -am -DskipTests
java -jar springboot-mybatis-plus/target/springboot-mybatis-plus.jar
```

服务信息：

| 项 | 值 |
|---|---|
| 端口 | `8989` |
| context-path | `/api/dev` |
| OpenAPI | `http://localhost:8989/api/dev/v3/api-docs` |
| Knife4j | `http://localhost:8989/api/dev/doc.html` |
| 交互学习前端 | `http://localhost:5190` |

## 四之一、交互学习前端

前端项目位于：

```text
/Users/zhaojh/FrontProjects/springboot-mybatis-plus-web
```

启动教程后端后执行：

```bash
cd /Users/zhaojh/FrontProjects/springboot-mybatis-plus-web
npm install
npm run dev
```

访问 `http://localhost:5190` 可直接学习；从门户应用中心进入时，门户会附带一次性 `portal_ticket`，前端再调用 `/portal/api/sso/exchange` 换取用户身份。前端开发代理会把 `/api/dev` 转发到本模块 `8989` 服务。

后端已增加 `GET /tutorial/role/list`，供前端 RBAC 页面加载全部角色；同时增加本地前端跨域配置，只允许 `http://localhost:5190` 与 `http://127.0.0.1:5190`。

## 五、学习路径

### 1. 教程入口

| 接口 | 方法 | 学习点 |
|---|---|---|
| `/tutorial/overview` | GET | 模块导航 |
| `/tutorial/check` | GET | 数据源连通性 |
| `/tutorial/plugins` | GET | 插件作用和风险 |
| `/tutorial/init` | POST | 初始化示例数据 |

```bash
curl http://localhost:8989/api/dev/tutorial/overview
curl http://localhost:8989/api/dev/tutorial/check
curl -X POST http://localhost:8989/api/dev/tutorial/init
```

### 2. BaseMapper 与单表 CRUD

保留原来的 `/user/*` 接口，适合第一次理解：

| 接口 | 方法 | 学习点 |
|---|---|---|
| `/user/addUser` | POST | `insertOrUpdate` |
| `/user/findUserById?id=` | GET | `selectById` |
| `/user/findAllUserList` | POST | QueryWrapper 动态条件 |
| `/user/listByLambda` | GET | LambdaQueryWrapper |
| `/user/page` | GET | 分页插件 |
| `/user/updateUserInfo` | POST | updateById |
| `/user/updateByWrapper` | POST | LambdaUpdateWrapper |
| `/user/deleteUserById?id=` | GET | 逻辑删除 |
| `/user/saveBatch` | POST | IService 批量保存 |
| `/user/autoFillDemo` | POST | MetaObjectHandler |
| `/user/logicDeleteDemo?id=` | GET | 观察 `deleted` 真实值 |

示例：

```bash
curl "http://localhost:8989/api/dev/user/page?current=1&size=10"
curl -X POST "http://localhost:8989/api/dev/user/saveBatch" \
  -H 'Content-Type: application/json' \
  -d '[{"username":"批量甲","password":"123456","phone":"13800000001","email":"a@example.com","className":"MP-01"}]'
```

### 3. XML 动态 SQL

| 接口 | 方法 | 学习点 |
|---|---|---|
| `/user/xmlPage?current=1&size=10` | POST | XML `<where>`、`<if>`、`<foreach>`、分页 |
| `/user/countByClass` | GET | XML 聚合统计 |
| `/tutorial/department/page` | GET | 部门分页 XML |
| `/tutorial/department/count` | GET | 多表聚合统计 |

重点：XML 自定义 SQL 不会自动追加 MP 的逻辑删除条件，必须自己写 `deleted = 0`。

### 4. 自动填充、逻辑删除、乐观锁

代码入口：

| 文件 | 说明 |
|---|---|
| `config/MybatisPlusConfig.java` | 统一注册插件和 MetaObjectHandler |
| `entity/BaseEntity.java` | 公共审计字段、逻辑删除、乐观锁 |
| `controller/UserController.java` | 自动填充和逻辑删除演示 |
| `service/ProductService` | 乐观锁扣库存 |

逻辑删除验证：

```bash
curl "http://localhost:8989/api/dev/user/logicDeleteDemo?id=1"
```

乐观锁验证：

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/product/deductOptimistic" \
  -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":1,"retryTimes":3}'
```

### 5. 枚举入库与 JSON TypeHandler

员工状态使用 `@EnumValue` 映射数据库整型 code，`extra_info` 使用 `JacksonTypeHandler` 映射 `Map<String, Object>`。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/employee/save" \
  -H 'Content-Type: application/json' \
  -d '{"empNo":"EMP900","name":"JSON员工","deptId":1,"salary":13000,"status":1,"extraInfo":{"level":"P5","city":"Shanghai"}}'

curl "http://localhost:8989/api/dev/tutorial/employee/detail?id=1"
```

### 6. 批量插入与自定义 SQL 注入器

`insertBatchSomeColumn` 来自自定义 SQL 注入器，适合学习“一条 INSERT 插入多行”的场景。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/employee/batch" \
  -H 'Content-Type: application/json' \
  -d '[{"empNo":"EMP901","name":"批量一","salary":10000},{"empNo":"EMP902","name":"批量二","salary":11000}]'

curl -X POST "http://localhost:8989/api/dev/tutorial/product/batch" \
  -H 'Content-Type: application/json' \
  -d '[{"productCode":"B901","productName":"批量商品一","price":10,"stock":10,"tags":["批量"]}]'
```

### 7. Active Record 模式

`Article` 实体继承 `Model<Article>`，所以实体自身可以调用 `insert/updateById/deleteById/selectCount`。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/article/active-record/insert" \
  -H 'Content-Type: application/json' \
  -d '{"title":"ActiveRecord 笔记","content":"实体自己访问数据库","status":0}'

curl "http://localhost:8989/api/dev/tutorial/article/published"
```

> 学习中可以用 Active Record 理解 MyBatis-Plus 能力，但复杂业务仍建议 Controller → Service → Mapper。

### 8. RBAC 多对多

员工、角色、员工角色中间表组成 RBAC 示例。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/role/save" \
  -H 'Content-Type: application/json' \
  -d '{"roleCode":"pm","roleName":"产品经理"}'

curl -X POST "http://localhost:8989/api/dev/tutorial/employee/assignRoles" \
  -H 'Content-Type: application/json' \
  -d '{"employeeId":1,"roleIds":[1,2]}'

curl "http://localhost:8989/api/dev/tutorial/role/list"
curl "http://localhost:8989/api/dev/tutorial/role/listByEmployee?employeeId=1"
```

### 9. 主从表订单

订单创建会执行：查员工、扣商品库存、保存订单主表、保存订单明细、更新订单总金额。任何一步失败都应回滚。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/order/create" \
  -H 'Content-Type: application/json' \
  -d '{"employeeId":1,"items":[{"productId":1,"quantity":1},{"productId":2,"quantity":2}]}'

curl "http://localhost:8989/api/dev/tutorial/order/detail?id=1"
curl "http://localhost:8989/api/dev/tutorial/order/page?current=1&size=10"
curl -X POST "http://localhost:8989/api/dev/tutorial/order/status?id=1&status=1"
```

### 10. 多租户插件

只对 `mp_tenant_*` 表追加 `tenant_id` 条件，避免影响旧 `user` 表。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/tenant/save" \
  -H 'Content-Type: application/json' \
  -d '{"accountNo":"T-A900","accountName":"租户账号示例"}'

curl "http://localhost:8989/api/dev/tutorial/tenant/search?keyword=T-A"
```

在应用日志中观察 SQL，应能看到类似：

```sql
AND tenant_id = 't001'
```

### 11. 动态表名插件

逻辑表 `mp_operation_log` 会被改写成物理表 `mp_operation_log_yyyyMM`。

```bash
curl -X POST "http://localhost:8989/api/dev/tutorial/operation-log/save" \
  -H 'Content-Type: application/json' \
  -d '{"operationModule":"learning","operationType":"dynamic-table","operationDetail":"写入 202612 表","operator":"student","tableSuffix":"202612"}'

curl "http://localhost:8989/api/dev/tutorial/operation-log/page?current=1&size=10&tableSuffix=202612"
```

如果当前月份不是 202612，需要先创建对应物理表，例如：

```sql
CREATE TABLE mp_operation_log_202701 LIKE mp_operation_log;
```

动态表名有两个强约束：

1. 后缀必须白名单校验，本模块只允许 6 位数字。
2. ThreadLocal 用完必须清理，否则线程池复用会串表。

## 六、代码结构

```text
com.example.mybatis
├── controller        入门 User 示例 + tutorial 高阶场景入口
├── service/impl      业务服务，负责事务、组装、插件结果解释
├── mapper            BaseMapper、XML 自定义 SQL、批量注入方法
├── entity            User、Employee、Product、Order、Article 等
├── enums             EmployeeStatus、ArticleStatus、OrderStatus
├── model/dto|vo      出入参和视图对象
└── config            MyBatis-Plus 插件、自动填充、SQL 注入器、动态表名
```

## 七、验证状态

本模块已通过：

```bash
mvn clean package -pl springboot-mybatis-plus -am -DskipTests
```

应用启动和文档入口已通过：

```bash
curl http://localhost:8989/api/dev/tutorial/overview
curl http://localhost:8989/api/dev/tutorial/plugins
curl http://localhost:8989/api/dev/v3/api-docs
```

涉及数据库写入的接口需要先启动 MySQL 并执行 `src/main/resources/db/mp-schema.sql` 后再验证。

更深入的插件原理和踩坑说明见 [docs/mybatis-plus-learning-guide.md](docs/mybatis-plus-learning-guide.md)。

## 八、注意事项

- 配置遵循仓库约定，不使用 `${...}` 占位符。
- Druid 必须使用 `druid-spring-boot-3-starter`：Boot 3 只读 `META-INF/spring/…AutoConfiguration.imports`，老的 `druid-spring-boot-starter` 靠 `spring.factories` 注册自动配置，在 Boot 3 下不生效，`spring.datasource.druid.*` 会被忽略、连接池退回 HikariCP 且没有 `/druid` 监控页。`application-dev.yml` 同时显式指定 `spring.datasource.type`。
- 开启 `wall` 防火墙后，无 `WHERE` 的 update/delete 会被 Druid 直接拒绝（与 MyBatis-Plus 的 `BlockAttackInnerInterceptor` 双重保护）；`log-impl: StdOutImpl` 与 `slf4j` 过滤器同时开启会打印两遍 SQL，学习时看一份即可。
- 本模块无测试代码，功能通过编译、启动和实际接口验证。
- 统一返回 `ResultBody`，异常由 `springboot-starter-web` 全局处理。
- 新表统一使用 `mp_` 前缀，避免影响最初 `user` 表。
