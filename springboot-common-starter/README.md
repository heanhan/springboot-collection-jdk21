# springboot-common-starter

全仓库业务模块复用的「地基」：公共组件与自定义 starter 集合（pom 聚合，7 个子模块）。

## 子模块与文档

| 子模块 | 内容 | 文档 |
|---|---|---|
| **springboot-common** | 统一返回体 `ResultBody<T>`（code/message/result）、错误码枚举 `CommonEnum`、业务异常 `BizException`、雪花 ID `Snowflake` | 本文件 |
| **springboot-starter-web** | `ExpandWebStarterAutoConfiguration` 自动装配；`ResponseBodyHandler` 统一包装返回；`GlobalExceptionHandler`/`ValidationExceptionHandle` 全局异常；knife4j 4.4.0 + springdoc 2.8.13 | 本文件 |
| **oauth-security-springboot-starter** | 下游微服务统一鉴权：JWK RS256 验签、Redis 登录态校验、`UserContextHolder`/`@CurrentUser` | [README](oauth-security-springboot-starter/README.md) |
| **auto-import-springboot-starter** | 自定义 starter 自动装配示例（`AutoConfiguration.imports`） | 本文件 |
| **mino-springboot-starter** | MinIO starter：`MinioConfig` + `MinioUtil` + `FileInfo` | 本文件 |
| **elasticsearch-springboot-starter** | ES starter（占位骨架） | 本文件 |
| **generator-mybatis-common** | MyBatis-Plus 代码生成器（`GeneratorCodeConfig`） | 本文件 |

## 接入方式

业务模块只需依赖（版本由根 pom `dependencyManagement` 管理，**不写 version**）：

```xml
<!-- 统一返回包装 + 全局异常 + 接口文档 -->
<dependency>
    <groupId>com.example.web</groupId>
    <artifactId>springboot-starter-web</artifactId>
</dependency>
```

联调示例见 [Springboot-test](../Springboot-test/README.md)（8887，文档 Basic 账号 `admin / 123456`）。

## 各 starter 所需配置（字面量写业务模块 resources 下 yml）

| starter | 必填配置 | 示例值 / 账号 |
|---|---|---|
| mino-springboot-starter | `minio.url / accessKey / secretKey / bucketName` | http://172.16.75.105:9000，`root / 12345678`，桶 `default-buckets` |
| oauth-security-springboot-starter | `oauth.security.jwk-uri` | http://localhost:9000/.well-known/jwks.json（详见其 README） |
| springboot-starter-web | 无（knife4j 文档 Basic 认证可选） | `knife4j.basic.username/password` |

## 维护约定

- 自动装配注册文件必须位于 `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`（放错位置会静默失效）。
- Filter 类型组件不要声明 `@Bean`（Boot 会双注册到 Servlet 容器），在过滤链内私有方法创建。
- 新增子模块：本聚合 pom 加 `<module>`，根 pom `dependencyManagement` 加 `${project.version}` 条目。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。