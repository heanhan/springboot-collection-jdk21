# springboot-validation

Jakarta Validation 参数校验示例：注解校验 + 分组校验，配合 `springboot-starter-web` 的全局校验异常处理统一输出错误信息。

## 一、技术栈与环境

- Spring Boot 3.5.16（随根 pom，JDK 21）+ `spring-boot-starter-validation`（Jakarta 命名空间）。
- **无中间件依赖**，克隆即可运行。

## 二、启动

```bash
mvn clean package -pl springboot-validation -am -DskipTests
java -jar springboot-validation/target/*.jar
# 或 IDE 直接运行 ValidationApplication
```

- 端口 **9310**，context-path **`/validate`**

## 三、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/validate/user/validateUserAttribution` | POST | 用户属性校验（`@NotNull`/`@NotBlank`/`@Size`/`@Email` 等 + 分组） |

```bash
# 触发校验失败，观察全局异常处理器的统一错误返回
curl -X POST http://localhost:9310/validate/user/validateUserAttribution \
  -H 'Content-Type: application/json' -d '{}'
```

## 四、代码结构

```
com.example.validation
├── controller        UserController（@Validated 触发校验）
└── model             入参 VO（校验注解与分组接口）
```

## 五、注意事项

- Boot 3 使用 `jakarta.validation.*`（非 javax）。
- 校验异常由 `springboot-starter-web` 的 `ValidationExceptionHandle` 统一转为 `ResultBody`。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。