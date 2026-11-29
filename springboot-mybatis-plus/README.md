# springboot-mybatis-plus

MyBatis-Plus 3.5.7 CRUD 示例：条件构造器查询、公共字段自动填充、XML mapper、DTO/VO 分离。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| ORM | MyBatis-Plus 3.5.7（`mybatis-plus-spring-boot3-starter`） |
| 连接池 | Druid（stat/wall/slf4j） |
| 数据库 | MySQL 8 |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| MySQL | **localhost:3306**，库 `springboot-mybatis` | `root / abcd@123456` |
| Druid 监控页 | 启动后 `/druid/` | `root / 123456` |

> 注意：本模块 dev 配置连接的是 **localhost** MySQL（与其他模块的 172.16.75.105 不同），
> 本地没有 MySQL 时把 `application-dev.yml` 的 url 改为 `172.16.75.105:3306` 即可。

**初始化数据库**：模块未附带 SQL 脚本，按实体 `com.example.mybatis.entity.User` 字段建 `user` 表
（含 `create_time` / `update_time` 等自动填充字段，参考 `MyMetaObjectHandler`）。

## 三、启动

```bash
mvn clean package -pl springboot-mybatis-plus -am -DskipTests
java -jar springboot-mybatis-plus/target/*.jar
# 或 IDE 直接运行 MybatisPlusApplication
```

- 端口 **8989**，无 context-path
- 验证：`curl "http://localhost:8989/user/findUserById?id=1"`

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/user/addUser` | POST | 新增用户（`@Validated` 参数校验） |
| `/user/findUserById?id=` | GET | 按 id 查询 |
| `/user/findAllUserList` | POST | 条件构造器查询列表 |
| `/user/updateUserInfo` | POST | 更新用户 |
| `/user/deleteUserById?id=` | GET | 删除用户 |

```bash
curl -X POST http://localhost:8989/user/addUser \
  -H 'Content-Type: application/json' -d '{"username":"张三","password":"123456","phone":"13800000000","email":"zhangsan@example.com"}'
```

## 五、代码结构

```
com.example.mybatis
├── controller        UserController
├── service / impl    业务分层
├── mapper            UserMapper（XML 位于 resources/mapper）
├── entity            User
├── model/dto、vo     出入参分离
└── config            MyMetaObjectHandler（create_time/update_time 自动填充）
```

## 六、注意事项

- 主键策略 `id-type: auto`（数据库自增），见 `application.yml`。
- 统一返回 `ResultBody`、全局异常处理由 `springboot-starter-web` 提供。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。