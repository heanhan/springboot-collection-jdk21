# springboot-mongodb

MongoDB 双访问方式示例：Spring Data Repository（`BooksRepository`）与 `MongoTemplate`（动态 Criteria 查询），含嵌套文档与索引管理。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| 存储 | MongoDB（spring-boot-starter-data-mongodb） |
| ID | `IdWorker` 雪花 ID |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MongoDB | 172.16.75.117:27017 | `mongo-test / 123456`（认证库与业务库均为 `mongo-test`） |
| MongoDB 备用实例 | 172.16.75.105:27017 | 7.0.14（二进制安装，常驻）；账号同上；切换时改 `application-dev.yml` 的 uri |

连接信息字面量写在 `src/main/resources/application-dev.yml`。无需建表，`/test/createCollection` 可创建集合。

## 三、启动

```bash
mvn clean package -pl springboot-mongodb -am -DskipTests
java -jar springboot-mongodb/target/*.jar
# 或 IDE 直接运行 MongoDBApplication
```

- 端口 **8830**，context-path **`/mongodb`**
- 验证：`curl http://localhost:8830/mongodb/test/getConnection`
- 注意：`redis-lettuce` 默认端口同为 8830，同时启动需调整其一。

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/mongodb/test/getConnection` | GET | 连通性检查 |
| `/mongodb/test/createCollection` | POST | 创建集合 |
| `/mongodb/test/addUserTestData` | GET | 灌入用户测试数据 |
| `/mongodb/books/findAllBooks` | POST | Repository 方式查询 |
| `/mongodb/books/findAllBooksAndPage` | POST | 分页查询 |
| `/mongodb/user/findAllUsers` | POST | MongoTemplate 动态条件查询（嵌套文档 User/Address/Favorites） |

## 五、代码结构

```
com.example.mongodb
├── controller        BooksController / UserController / TestController
├── service / impl    业务分层
├── repository        BooksRepository（Spring Data）
├── entity            Books / User（嵌套 Address、Favorites）
└── utils             IdWorker；IndexService 索引管理
```

## 六、注意事项

- 统一返回 `ResultBody`、全局异常处理由 `springboot-starter-web` 提供。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。