# springboot-parameter

Web 参数接收方式对比示例：`@RequestBody` / `@RequestParam` / `@PathVariable` / `HttpServletRequest` / VO 对象绑定 / 数组参数。

## 一、技术栈与环境

- Spring Boot 3.5.16（随根 pom，JDK 21）+ `springboot-starter-web`（统一返回 / 全局异常）。
- **无中间件依赖**，克隆即可运行。

## 二、启动

```bash
mvn clean package -pl springboot-parameter -am -DskipTests
java -jar springboot-parameter/target/*.jar
# 或 IDE 直接运行 ParameterApplication
```

- 端口 **9800**，context-path **`/parameter`**

## 三、主要接口（参数接收方式对比）

| 接口 | 方法 | 接收方式 |
|---|---|---|
| `/parameter/user/findUserDetail` | GET | `@RequestParam` 散参 |
| `/parameter/user/findUserDetailByPathVariable/{id}/{userName}` | GET | `@PathVariable` 路径参数 |
| `/parameter/user/findUserDetailByRequest`（1 变体） | GET | `HttpServletRequest` 手动取参 |
| `/parameter/user/findUserDetailByVo` | GET | VO 对象自动绑定 |
| `/parameter/user/findUseByArray` | GET | 数组 / 集合参数 |
| `/parameter/user/findUserByCondition` | POST | `@RequestBody` JSON |

```bash
curl "http://localhost:9800/parameter/user/findUserDetail?id=1&userName=张三"
curl -X POST http://localhost:9800/parameter/user/findUserByCondition \
  -H 'Content-Type: application/json' -d '{"id":1,"userName":"张三"}'
```

## 四、代码结构

```
com.example.parameter
├── controller        UserController（各接收方式集中对比）
└── model             入参 VO
```

项目约定见仓库根 [AGENTS.md](../AGENTS.md)。