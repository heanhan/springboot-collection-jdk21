# Springboot-test

公共 starter 联调示例：验证 `springboot-starter-web` 的统一返回包装、全局异常处理、knife4j 接口文档。

## 一、技术栈与环境

- Spring Boot 3.5.16（随根 pom，JDK 21）。
- 依赖 `com.example.web:springboot-starter-web`（版本由根 pom 管理）。
- **无中间件依赖**，克隆即可运行。

## 二、默认账号（接口文档 Basic 认证）

| 入口 | 账号 | 密码 |
|---|---|---|
| knife4j 文档 `http://localhost:8887/test/doc.html` | `admin` | `123456` |

配置位于 `application-dev.yml` 的 `knife4j.basic`。

## 三、启动

```bash
mvn clean package -pl Springboot-test -am -DskipTests
java -jar Springboot-test/target/*.jar
# 或 IDE 直接运行 TestApplication
```

- 端口 **8887**，context-path **`/test`**
- 文档：`http://localhost:8887/test/doc.html`、`/test/v3/api-docs`

## 四、主要接口

| 接口 | 方法 | 验证点 |
|---|---|---|
| `/test/starter/test1` | POST | Controller 直接返回对象 → `ResponseBodyHandler` 自动包装 `ResultBody` |
| `/test/exception/testException1` | POST | 抛 `BizException` → 全局异常处理器统一错误码 |
| `/test/body/body`、`/test/body/bodyParamHeaderPath/{id}` | POST | 请求体 / Header / 路径参数组合接收 |

```bash
curl -X POST http://localhost:8887/test/starter/test1 \
  -H 'Content-Type: application/json' -d '{}'
```

## 五、代码结构

```
com.example.test
└── Controller        TestStarterController / TestExceptionController / BodyController
```

## 六、注意事项

- 已配置 spring-boot-maven-plugin `repackage` + `mainClass`，产出可执行 fat jar。
- knife4j 传递的 springdoc 2.3.0 与 Boot 3.5 不兼容，根 pom 已覆盖为 2.8.13。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。