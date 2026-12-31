# springboot-collection-jdk21

> 基于 **JDK 21 + Spring Boot 3.5.16 + Maven（3.9.x）** 的多模块学习 / 实战合集工程。
> 每个模块聚焦一个技术专题（持久层、缓存、消息、搜索、安全、AI、DDD 微服务等），可独立启动、独立验证。
> 共性开发约定见 [AGENTS.md](AGENTS.md)。

---

## 一、环境与构建

| 项 | 说明 |
|---|---|
| JDK | 21（Oracle OpenJDK 21，编译 source/target 均为 21） |
| Spring Boot | 3.5.16（根 pom `boot-version` 统一管理，jakarta 命名空间） |
| 构建工具 | Maven 多模块，根 pom `packaging=pom` |
| 编码 | UTF-8，编译开启 `-parameters`（Spring 反射需要参数名） |
| 全局共享依赖 | Lombok（注解处理器已在根 pom 配置）、Fastjson2（经 `com.alibaba:fastjson` 2.0.32 兼容包引入） |

### 版本管理机制（根 pom 的关键设计）

- `spring-boot-dependencies` 以 **`import` 方式引入 BOM**（非 parent 继承），且**放在 `dependencyManagement` 的最后**。
- 需要覆盖 BOM 管理版本的依赖（如 `hibernate-core`、`commons-lang3`、`netty-resolver-dns`）必须**声明在 BOM 之前**，遵循 dependencyManagement「先声明者胜出」规则。
- **springdoc 兼容性覆盖**：knife4j 4.4.0 传递的 springdoc 2.3.0 与 Boot 3.5.x / Spring Framework 6.2 不兼容（调用 `/v3/api-docs` 报 `NoSuchMethodError: ControllerAdviceBean.<init>`），根 pom 已显式声明 `springdoc-openapi-starter-webmvc-ui` **2.8.13** 覆盖其传递版本；`springboot-ddd-project` 自管 `springdoc.version`，已同步升级为 2.8.13（根 pom 覆盖对自带 dependencyManagement 的子工程不生效）。
- 所有第三方依赖版本集中在根 pom `<properties>` + `<dependencyManagement>`；内部公共模块（springboot-common、springboot-starter-web、各 starter）也统一在根 pom 管理版本（`${project.version}`），**子模块引用一律不写 version**。
- 插件版本由 `pluginManagement` 统一管理（spring-boot-maven-plugin、maven-resources-plugin）。

### 常用命令

```bash
# 全量编译（首次构建会按 reactor 顺序先装公共模块）
mvn clean install -DskipTests

# 只构建某个模块及其依赖
mvn clean install -pl springboot-jpa -am -DskipTests

# 运行（各模块均为可执行 fat jar，spring-boot-maven-plugin repackage）
java -jar springboot-jpa/target/springboot-jpa.jar
```

> 外部中间件（MySQL / Redis / RocketMQ / MongoDB / ES / MinIO 等）需按各模块配置先行准备；未接入 Nacos 的模块查看 `application-*.yml`，门户 / OAuth / 网关链路查看对应 Nacos data-id。
> 本地开发公共中间件部署在虚拟机 `172.16.75.105`：MySQL `3306`、Redis `6379`、Nacos 3.x 服务端 `8848`（gRPC `9848`，管理平台 `http://172.16.75.105:8080/`）、MinIO `9000`（`root / 12345678`）、MongoDB `27017`（`mongo-test / 123456`）、Elasticsearch 7.17.20 `9200`（`elastic / abcd@123456`）、Kibana `http://172.16.75.105:5601/`（中文界面，UI 登录同 ES 账号）、Logstash `5044` + Filebeat（服务日志落服务器 `/opt/logs/*.log` 自动采集入 ES）；RocketMQ 4.9.6（`9876`）+ Dashboard（`8180`）已装但**默认停止**（服务器 3.8G 内存不足以全部常驻），用前 `systemctl start rocketmq-nameserver rocketmq-broker rocketmq-dashboard`。安装布局与常驻策略详见 `AGENTS.md`「本地中间件环境」节。
> 门户 / OAuth / 网关使用命名空间 `springboot-jdk21`（`843357a7-a777-432e-8177-4cd4b695b5fb`）与 `DEFAULT_GROUP`，配置边界见 [AGENTS.md「配置文件」](AGENTS.md#配置文件)。

---

## 二、模块总览

| 模块 | 端口 | 专题 | 模块文档 |
|---|---|---|---|
| springboot-common-starter | — | 公共组件与自定义 starter 集合（pom 聚合） | [README](springboot-common-starter/README.md) |
| springboot-jpa | 8388（context-path `/jpa`） | Spring Data JPA + Hibernate 6.2 + Druid | [README](springboot-jpa/README.md) |
| springboot-mybatis-plus | 8989（context-path `/api/dev`）；交互前端 5190 | MyBatis-Plus 从入门到高阶场景学习教程：CRUD、分页、XML、JSON、枚举、批量、乐观锁、多租户、动态表名 | [README](springboot-mybatis-plus/README.md) |
| springboot-mongodb | 8830 | MongoRepository + MongoTemplate | [README](springboot-mongodb/README.md) |
| springboot-mysql-sharding | 9090（context-path `/sharding`） | ShardingSphere-JDBC 5.5.3 驱动模式学习案例：分库分表 / 自定义算法 / Hint / 绑定表 / 广播表 / 读写分离 / 字段加密 / 影子库（5 个 profile 各一套库） | [README](springboot-mysql-sharding/README.md) |
| dynamic-datasource-jpa | 8200 | 多租户动态数据源 + RBAC + JWT 双 Token | [README](dynamic-datasource-jpa/README.md) |
| dynamic-datasource-mybatis | 8210 | MyBatis 版动态数据源（骨架） | [README](dynamic-datasource-mybatis/README.md) |
| redis-lettuce | 8830 | spring-data-redis + Lettuce 连接池 | [README](redis-lettuce/README.md) |
| springboot-redisson | 8440 | Redisson 分布式锁 / 库存扣减 | [README](springboot-redisson/README.md) |
| springboot-rocketmq | 11001 / 11002 | RocketMQ 生产 / 消费全场景 + 消息可靠性落库 | [README](springboot-rocketmq/README.md) |
| springboot-elasticsearch | 9070 | ES 7.17.20（Repository / REST client / java client） | [README](springboot-elasticsearch/README.md) |
| springboot-minio | 8990 | MinIO 对象存储 Spring Boot 学习教程：桶、上传下载、预览、Range、预签名、直传、分片、缩略图、元数据、生命周期 | [README](springboot-minio/README.md) |
| springboot-oauth | 9000 | OAuth2 授权中心（授权码 SSO + 双 Token）+ Vue3 管理前端 | [README](springboot-oauth/README.md) |
| springboot-gateway | 8080 | Spring Cloud Gateway 统一入口、可配置统一鉴权（JWK 验签 + 白名单）、Nacos 负载均衡、CORS 与 Redis 限流 | [README](springboot-gateway/README.md) |
| springboot-portal | 9100（context-path `/portal`） | 企业门户：应用接入、SSO、消息待办、收藏、审计与监控 | [README](springboot-portal/README.md) |
| springboot-active7 | 8890 | Activiti 7 请假工作流 + JWT + RBAC | [README](springboot-active7/README.md) |
| springboot-parameter | 9800 | Web 参数接收方式示例 | [README](springboot-parameter/README.md) |
| springboot-validation | 9310 | Jakarta Validation 参数校验 | [README](springboot-validation/README.md) |
| Springboot-test | 8887 | 公共 starter（统一返回 / 全局异常）联调示例 | [README](Springboot-test/README.md) |
| any_position_start_file | — | 配置文件外置（WAR 部署场景），EnvironmentPostProcessor | [README](any_position_start_file/README.md) |
| springboot-limit-interface | 8080（默认） | 接口限流（占位骨架） | [README](springboot-limit-interface/README.md) |
| springboot-ai | 见下文 | AI 专题聚合（Spring AI / LangChain4j / AI Alibaba / AgentScope） | [README](springboot-ai/README.md) |
| springboot-ddd-project | 8081~8088 | DDD 电商微服务全链路（10 个子模块） | [README](springboot-ddd-project/README.md) |

> 每个模块的 README 均自包含：技术栈、中间件地址与账号、默认业务账号、初始化脚本、启动步骤与接口示例，新人可从零上手。
> 跨模块公共文档在 [doc/](doc/README.md)：[中间件使用文档](doc/middleware-usage.md)（连接 / 账号 / 配置示例 / 验证）与[中间件部署文档](doc/middleware-deployment.md)（172.16.75.105 从零安装 / 重装 / 踩坑 / 常驻策略）。

> 注意：`redis-lettuce` 与 `springboot-mongodb` 默认端口都是 8830，多个 AI 模块默认 8080，同时启动时需调整端口。

---

## 三、公共组件：springboot-common-starter

所有业务模块复用的「地基」，含 7 个子模块：

| 子模块 | 内容 |
|---|---|
| **springboot-common** | 统一返回体 `ResultBody<T>`（code / message / result）、错误码枚举 `CommonEnum`（实现 `BaseErrorInfoInterface`）、业务异常 `BizException`、雪花 ID `Snowflake` |
| **springboot-starter-web** | `ExpandWebStarterAutoConfiguration` 自动装配；`ResponseBodyHandler`（`ResponseBodyAdvice` 把 Controller 返回值统一包装为 `ResultBody`，已包装的跳过）；`GlobalExceptionHandler` / `ValidationExceptionHandle` 全局异常与参数校验异常处理；接口文档 knife4j 4.4.0 + springdoc 2.8.13（根 pom 覆盖传递版本，适配 Boot 3.5.16） |
| **oauth-security-springboot-starter** | 下游微服务统一鉴权：JWK RS256 离线验签、Redis 登录态二次校验、`UserContextHolder` / `@CurrentUser` 当前用户上下文、可配置公开路径与整体开关，业务代码零 Security 配置。详见 [starter README](springboot-common-starter/oauth-security-springboot-starter/README.md) |
| **auto-import-springboot-starter** | 自定义 starter 自动装配示例（`AutoConfiguration.imports`） |
| **mino-springboot-starter** | MinIO starter：`MinioConfig` + `MinioUtil` + `FileInfo` |
| **elasticsearch-springboot-starter** | ES starter（占位骨架） |
| **generator-mybatis-common** | MyBatis-Plus 代码生成器（`GeneratorCodeConfig`） |

**接入方式**：业务模块只需依赖 `com.example.web:springboot-starter-web`（版本由根 pom 管理），即可获得统一返回包装与全局异常处理。

---

## 四、数据持久层模块

### springboot-jpa
- Spring Data JPA + 显式指定 Hibernate 6.2.7（排除 starter 传递版本）+ Druid 连接池（stat/wall/slf4j 监控）。
- 示例：`Person` / `WorkInfo` 关联查询、`BaseEntity` 公共字段、`JpaConverterListJson`（List ↔ JSON 字段转换器）、DTO/VO 分离（`model/dto`、`model/vo`）。

### springboot-mybatis-plus
- MyBatis-Plus 3.5.7 完整学习模块：保留原 `user` 单表示例，同时新增 `mp_*` 教程表，覆盖 BaseMapper、IService、QueryWrapper / LambdaQueryWrapper、分页插件、XML 动态 SQL、多表 JOIN、聚合统计、自动填充、逻辑删除、乐观锁、条件更新、枚举入库、JSON TypeHandler、Active Record、自定义 SQL 注入器、RBAC 多对多、主从表订单事务、多租户插件和动态表名插件。
- 初始化脚本在 `springboot-mybatis-plus/src/main/resources/db/mp-schema.sql`；启动后先访问 `/api/dev/tutorial/overview`、`/api/dev/tutorial/check`、`/api/dev/tutorial/init`，再按模块 README 的学习路径验证接口。

### springboot-mongodb
- 双访问方式：`BooksRepository`（Spring Data Repository）与 `MongoTemplate`（动态 Criteria 查询）；`IdWorker` 雪花 ID；嵌套文档（User/Address/Favorites）与索引管理 `IndexService`。

### dynamic-datasource-jpa（最完整的单体示例）
- **多租户动态数据源**：`DynamicDataSource`（AbstractRoutingDataSource）+ `DataSourceAspect` 按租户切换；租户生命周期管理（创建 / 续期 / 销毁 / 供给任务重试）。
- **安全**：Spring Security + JWT 双 Token（access/refresh），`TokenStore` 有内存与 Redis 两种实现，refresh token 防重放；RBAC 动态鉴权 `RbacAuthorizationManager`。
- **集群一致性**：数据源变更经 Redis pub/sub 广播（`DataSourceChangePublisher/Listener`）；租户数据源健康检查与指标（Actuator）。
- 本地开发凭据直接写在 resources 下的 `application.yml` / `application-dev.yml`（项目约定：禁止 `config/application-local.yml` 外置配置形式）。

### dynamic-datasource-mybatis
- MyBatis 版动态数据源示例骨架，结构与其他模块一致，可按需扩展。

### springboot-mysql-sharding（ShardingSphere-JDBC 学习案例）
- **接入方式**：驱动模式。`spring.datasource.driver-class-name` 换成 `ShardingSphereDriver`，
  `url` 写成 `jdbc:shardingsphere:classpath:sharding/xxx.yaml`；真实数据源、连接池与全部规则都声明在 YAML 里。
  5.3.0 起官方移除 spring-boot-starter，且 `shardingsphere-jdbc` 对各特性模块是 test scope，
  用哪个特性就必须显式依赖哪个模块（根 pom 已逐个声明 5.5.3 版本）。
- **5 个场景 = 5 个 Spring Profile = 5 套独立物理库**，互不干扰：
  `sharding`（分库分表 + 绑定表 + 广播表 + 分布式主键 + Hint + 分片审计）、
  `custom`（SPI 自定义分片算法：`USER_ID_ABS_MOD_DB` / `COMMENT_MONTH_TABLE` / `TABLE_INDEX_FROM_HINT`）、
  `readwrite`（一写二从 + ROUND_ROBIN + `transactionalReadQueryStrategy: PRIMARY`）、
  `encrypt`（密文列 + MD5 辅助查询列，等值改写与自动解密）、
  `shadow`（按 `stress_tag` 列值整库切影子库）。启动示例 `--spring.profiles.active=dev,sharding`。
- **教学要点**（均对照 5.5.3 源码核对）：`ShardingStandardRouteEngine` 中「库表策略都为 hint 才整体走 hint 路由」，
  故 Hint 分片专门建了 `t_travel_route_log`；内置 `MOD` 用 `BigInteger.mod`（欧几里得取模，恒非负），
  与 `Math.abs(v % c)` 在 `count≥3` 且负值时结果不同；加密列 `LIKE` 会抛
  `MissingMatchedEncryptQueryAlgorithmException`；5.5 的影子特性是「影子库」而非旧的影子表前缀。
- **约定**：分片表主键不使用 AUTO_INCREMENT，由 SNOWFLAKE 生成（实体仍写 `GenerationType.IDENTITY`，
  靠 `getGeneratedKeys()` 回读框架注入的 ID）；广播表主键由应用侧 `Snowflake` 显式赋值；
  `ddl-auto: none`，库表全部由 `src/main/resources/sql/01-schema.sql` 建立。
- **上手**：`bash springboot-mysql-sharding/scripts/init-sharding-mysql.sh`（建表 + 灌读写分离演示数据，幂等；
  该场景三库未配真实主从复制，必须靠 `02-seed-readwrite.sql` 的 remark 标记才能观察轮询）→
  按场景启动 → 看日志中 `ShardingSphere-SQL` 的 Logic SQL / Actual SQL。
  接口文档 <http://localhost:9090/sharding/doc.html>，场景导览 `GET /sharding/api/tutorial/guide`。
- **原理文档**：`springboot-mysql-sharding/docs/shardingsphere-learning-guide.md`（21 章，含行内表达式语法、
  内置算法 props 全表、排错速查表与自测题）。

---

## 五、缓存与分布式

### redis-lettuce
- `spring-boot-starter-data-redis` + Lettuce 连接池；`RedisTemplateConfig` 自定义序列化；`RedisUtil` 静态工具封装；SysUser 缓存读写示例。

### springboot-redisson
- Redisson 3.27.0；`ReduceService` 演示分布式锁下的订单创建 + 库存扣减（Order/Storage），防止超卖。

---

## 六、消息：springboot-rocketmq

两个可独立启动的子模块：`rocketmq-product`（11001）/ `rocketmq-consume`（11002）。详见 [模块 README](springboot-rocketmq/README.md)。

- **生产者场景**：同步 / 异步回调 / 单向 / 延迟 / 顺序 / 批量 / 事务 / Tag&Key。
- **消费者场景**：并发 / 顺序 / 广播 / Tag 过滤 / 失败重试 / 批量 / 事务 / 生命周期定制（位点与 ack 控制）。
- **消息可靠性（三表分离）**：`mq_produce_record`、`mq_consume_record`（按消费组幂等）、`mq_message_retry`（生产 / 消费失败统一落重试表，定时调度重发 / 重消费）。
- **JUC 异步落库**：成功状态回写走独立线程池（有界队列 + CallerRunsPolicy 背压 + 优雅停机），失败入重试表同步执行。
- **版本决策**：Boot 3（jakarta）必须用 rocketmq-spring-boot-starter 2.3.x；starter 传递的 client 5.x remoting 协议向下兼容 4.9.x broker，不强行降级 client。

---

## 七、搜索与对象存储

### springboot-elasticsearch
- ES 7.17.20，三种访问方式并存：Spring Data Repository（`DiscussPostRepository`）、REST 客户端工具（`ElasticsearchUtils`）、自定义 DAO（`ShopDao/Impl`，复杂检索）。

### springboot-minio
- MinIO 8.5.2 对象存储 Spring Boot 学习模块，按“桶管理、上传场景、对象查看、对象维护、临时访问、分片上传、图片头像、元数据标签版本、旧接口兼容”分组提供示例接口。
- 保留历史 `/file/*` 路径，内部已迁移到 `MinioBucketService`、`MinioObjectService`、`MinioAccessService` 等新服务层；教程入口为 `/tutorial/index`、`/tutorial/config`、`/tutorial/init-buckets`。
- 覆盖真实项目常见能力：文本/表单/批量/流式/本地文件上传、CSV 报表生成、对象列表与目录浏览、下载/预览/HTTP Range 分段、复制到本地、回收站软删除、预签名 GET/PUT、浏览器表单直传、匿名公共读、大文件分片合并、头像缩略图、用户元数据、对象标签、版本历史、生命周期和容量统计。
- 配置拆为两层：`minio.*` 给公共 starter 创建 `MinioClient`，`minio-tutorial.*` 给教程业务场景指定示例桶、上传限制、分片大小、本地目录和文件类型白名单。详见 [模块 README](springboot-minio/README.md)。

---

## 八、安全与工作流

### springboot-oauth
- `springboot-oauth-auth`（9000）：统一登录鉴权授权中心（Boot 3.5.16 统一栈）—— 标准 OAuth2.0 授权码模式 + SSO（登录页/授权确认页、PKCE S256）、`/oauth/token` 统一支持 authorization_code / refresh_token / client_credentials；RSA JWT（JWK 端点）、Redis 双 Token、验证码、登录失败锁定、RBAC 动态权限缓存、用户 / 角色 / 权限 / 菜单 / OAuth Client（含 redirect_uris）管理接口。模块详解见 [模块 README](springboot-oauth/springboot-oauth-auth/README.md)，接入说明见 [INTEGRATION.md](springboot-oauth/springboot-oauth-auth/INTEGRATION.md)。
- 管理前端 `admin-web`：Vue 3 + TypeScript + Vite + Element Plus + Pinia（`npm run dev` / `npm run build`），**已迁出本仓库**，独立维护于 `/Users/zhaojh/FrontProjects/admin-web`，新人使用指南与默认账号见该目录下的 README.md。

### springboot-portal / springboot-gateway
- `springboot-portal`（9100，context-path `/portal`）：企业门户后端，使用 MyBatis-Plus + MySQL 管理应用、收藏、最近访问、公告、待办、访问日志与审计日志；提供工作台统计、应用排行、QPS、错误率、平均延迟和服务健康检查。
- 登录、刷新、退出与当前用户统一代理 `springboot-oauth`，门户不保存用户名密码；Access Token 仅由前端保存在内存，Refresh Token 使用 HttpOnly + SameSite=Lax Cookie。
- 应用访问生成 60 秒一次性 Redis SSO 票据，门户通过 `/portal/api/sso/exchange` 原子消费；ADMIN 角色可管理应用、公告并查看审计与监控。
- `springboot-gateway`（8080）：Spring Cloud Gateway 统一入口，在 `springboot-jdk21` 命名空间通过 Nacos + LoadBalancer 发现并转发 `oauth-auth-service` 与 `portal-service`，保留 `/portal` context-path；提供全局 CORS、请求追踪 ID 与基于真实客户端 IP 的 Redis 限流。
- **统一鉴权架构**：网关 `gateway.auth` 可配置验签（JWK 离线验签 + 白名单 + 剥离伪造 `X-User-*` 头，`enabled=false` 退化纯路由）；门户接入 `oauth-security-springboot-starter` 自行验签取用户（`UserContextHolder` / `@CurrentUser`），不自写 Security 配置，有/无网关两种形态均可工作，详见 [INTEGRATION.md 第七章](springboot-oauth/springboot-oauth-auth/INTEGRATION.md)。
- 前端独立维护于 `/Users/zhaojh/FrontProjects/portal-web`，技术栈为 Vue 3 + TypeScript + Vite + Element Plus + Pinia + Vue Router + Axios + ECharts。
- `MyBatis-Plus 学习台` 的外部前端独立维护于 `/Users/zhaojh/FrontProjects/springboot-mybatis-plus-web`，本地端口 `5190`，门户 `appKey` 为 `mybatis-plus`；点击门户应用后通过一次性 `portal_ticket` 调用 `/portal/api/sso/exchange` 建立学习台用户上下文。
- 数据库脚本位于 `springboot-portal/src/main/resources/sql/`；三个服务本地仅保留 Nacos 引导配置，业务配置发布到 `springboot-jdk21` 命名空间：共享配置为 `oauth-auth-service.yml` / `portal-service.yml` / `portal-gateway.yml`，dev 配置为对应 `-dev.yml`，均属 `DEFAULT_GROUP`。远程配置修改后，数据源、路由等启动期绑定项需要重启。

### springboot-active7
- Activiti 7.1.0.M6 请假流程 Demo：流程部署 / 发起 / 审批 / 驳回，年假余额与流水（`LeaveBalance/LeaveRecord`），监听器 `LeaveEndListener`；Spring Security + JWT + RBAC；自带演示数据初始化与前端页面。详见 [模块 README](springboot-active7/README.md)。

---

## 九、Web 基础专题

| 模块 | 说明 |
|---|---|
| springboot-parameter | `@RequestBody` / `@RequestParam` / `@PathVariable` 等各种参数接收方式对比 |
| springboot-validation | Jakarta Validation 注解校验 + 分组校验，配合全局校验异常处理 |
| Springboot-test | 引入 springboot-starter-web，验证统一返回包装、全局异常、自定义 starter 与 knife4j 接口文档（`/test/doc.html`、`/test/v3/api-docs`，Basic 认证）；已配置 spring-boot-maven-plugin `repackage` + `mainClass`，产出可执行 fat jar |
| any_position_start_file | **配置文件外置**：`ConfEnvironmentPostProcessor`（EnvironmentPostProcessor）在启动时从 WAR 外部任意路径加载 `application-*.properties`，解决多现场部署反复改包内配置的问题；WAR 打包 + `ServletInitializer` |

---

## 十、AI 专题：springboot-ai

| 子模块 | 技术栈 | 说明 |
|---|---|---|
| springboot-spring-ai | Spring AI 2.1.0 / Spring Boot 4.2.0 | 知识问答与知识整理学习项目：基础问答、SSE、Embedding、知识检索与 RAG、Session 会话记忆、MySQL/JPA + pgvector 持久化、MCP Server/Client、Observation 与 Prometheus 指标（8088） |
| springboot-langchain4j | LangChain4j 1.0.0 | LangChain4j Chat 示例（9620） |
| springboot-ai-alibaba-items / hello | Spring AI Alibaba 2.1.0.1 / Spring Boot 4.2.0（DashScope） | DashScope 对话、SSE 流式、参数覆盖、结构化输出、@Tool 工具调用、Session 多轮记忆、ReactAgent（8080） |
| springboot-ai-alibaba-items / tcm | Spring AI Alibaba 2.1.0.1 + ReactAgent / Skills / StateGraph | 中医多智能体示例：危险信号规则分诊 → 急诊分支或张仲景 Agent（六经辨证 + 配伍禁忌工具 + 会话记忆，8091） |
| springboot-agent-scope | AgentScope Java 2.0.4 | **旅游多智能体 + RAG**：路由 Agent → 专家 Agent → 汇总 Agent；知识正文 MySQL + JPA，向量检索 PostgreSQL pgvector（应用层 JDBC），Embedding 走 OpenAI 兼容接口；两层长期记忆本地文件存储 |
| springboot-agent-scope / harness | AgentScope Java 2.0.4 | **Harness 全能力学习台**（8095，无数据库）：核心组件 + Harness 17 个知识点逐项演示——权限/HITL、上下文压缩、工作区、记忆、三种文件系统、Docker 沙箱、子 Agent、技能、计划模式、Channel 网关 |

springboot-spring-ai 的五个学习阶段、接口清单、源码阅读顺序和联调记录见 [Spring AI 学习模块 README](springboot-ai/springboot-spring-ai/README.md)；springboot-ai-alibaba-items 的升级说明、接口示例与代码教程见 [Spring AI Alibaba 学习模块 README](springboot-ai/springboot-ai-alibaba-items/README.md)。agent-scope 拆分 `springboot-agent-scope-api`（公共请求 / 响应模型）、`springboot-agent-scope-travel`（旅游业务实现）与 `springboot-agent-scope-harness`（Harness 全能力学习台），学习文档见 [模块 README](springboot-ai/springboot-agent-scope/README.md) 与其 `docs/` 目录（架构、开发指南、RAG、长期记忆四篇），以及 [Harness 学习台 README](springboot-ai/springboot-agent-scope/springboot-agent-scope-harness/README.md) 与 [Harness 学习指南](springboot-ai/springboot-agent-scope/springboot-agent-scope-harness/docs/harness-learning-guide.md)（17 个知识点）。

---

## 十一、DDD 微服务：springboot-ddd-project

电商核心链路（下单 → 支付 → 发货 → 签收）的 DDD 战略 + 战术设计实战，详见 [模块 README](springboot-ddd-project/README.md)、[新手指南](springboot-ddd-project/docs/ddd-beginner-guide.md)、[运行与验收手册](springboot-ddd-project/docs/operations.md)。

### 服务划分

| 端口 | 模块 | 限界上下文 |
|---|---|---|
| — | ddd-common | 共享内核：Money / Address / DomainEvent / Result / BusinessException / EventOutbox / EventInbox |
| — | ddd-api-contract | 发布语言：Feign 接口 + DTO + 跨上下文集成事件 |
| 8081 | ddd-auth-service | 认证鉴权（注册 / 登录 / 双 Token / 黑名单） |
| 8082 | ddd-user-service | 用户中心（资料 / 地址簿 / RBAC） |
| 8083 | ddd-product-service | 商品目录（SPU / SKU / 类目 / 品牌） |
| 8084 | ddd-inventory-service | 库存（预占 / 实扣 / 释放 / 流水） |
| 8085 | ddd-order-service | 订单（聚合根 / 状态机 / 领域事件 / 超时关单） |
| 8086 | ddd-payment-service | 支付（支付单 / 退款单 / 渠道适配） |
| 8087 | ddd-logistics-service | 物流履约（发货单 / 轨迹 / 签收） |
| 8088 | ddd-cart-service | 购物车 |

### 分层与依赖方向（严格单向）

```
interfaces → application → domain ← infrastructure
```

- `interfaces`：Controller / DTO / Assembler / InternalFacade。
- `application`：Command / ApplicationService（事务边界）/ port（防腐层网关接口）/ Listener。
- `domain`：纯 POJO，聚合根 / 实体 / 值对象 / 领域事件 / 仓储接口 / 领域服务 / 状态机，**禁止依赖 Spring / JPA**。
- `infrastructure`：PO / Dao / Converter / RepositoryImpl、Feign rpc、RocketMQ mq、Redis cache、config。

### 关键机制

- **数据迁移**：Flyway（`db/migration`），JPA `ddl-auto: validate`。
- **可靠事件**：本地 Outbox（业务与 `t_event_outbox` 同事务）+ 后台投递；消费端 EventInbox（Redis 租约防并发 + 完成标记）+ 数据库唯一约束兜底幂等。
- **跨服务通信**：同步 OpenFeign（ddd-api-contract），异步 RocketMQ 集成事件。
- **本地环境**：`docker-compose.yml` 提供 MySQL / Redis / RocketMQ；`scripts/e2e*.sh` 为端到端验证脚本。
- 使用 JDK 21 特性：record、sealed interface、pattern matching 等。

---

## 十二、共性开发习惯（速览）

完整约定见 [AGENTS.md](AGENTS.md)，此处摘要：

1. **分层结构**：`controller → service（接口）→ service/impl → dao / mapper / repository`，实体放 `entity`（或 DDD 的 po），出入参模型放 `model/dto`、`model/vo`。
2. **统一返回**：Controller 返回 `ResultBody.success(...)`；业务错误抛 `BizException`（错误码枚举实现 `BaseErrorInfoInterface`），由全局异常处理器兜底。
3. **依赖注入**：字段注入 `@Resource`（jakarta 命名空间）；Lombok `@Data` / `@Slf4j` 简化样板代码。
4. **配置**：未接入 Nacos 的模块用 `application.yml` / `application-dev.yml` / `application-prod.yml`；门户 / OAuth / 网关本地仅保留 Nacos 引导，业务配置通过显式 `spring.config.import` 从 `springboot-jdk21` 命名空间加载。**配置值一律写字面量，禁止 `${...}` 占位符**。
5. **命名后缀**：`XxxApplication`、`XxxController`、`XxxService` / `XxxServiceImpl`、`XxxDao` / `XxxMapper` / `XxxRepository`、`XxxVo` / `XxxDto`（DDD 模块用 `DTO` / `PO` / `Command` / `Assembler` / `Converter`）。
6. **注释**：中文注释，类头 Javadoc，关键版本选型决策直接写在 pom 注释里（如 rocketmq starter 与 broker 的兼容性说明）。
7. **打包**：可执行模块配置 spring-boot-maven-plugin `repackage` + 显式 `mainClass` + `finalName`；WAR 模块（any_position_start_file）用 `ServletInitializer`。
8. **验证**：不写测试代码，通过编译、打包、启动和实际调用接口验证功能。

---

## 十三、文档索引

- [RocketMQ 模块 README](springboot-rocketmq/README.md) —— 版本选型、环境准备、场景清单
- [Activiti7 模块 README](springboot-active7/README.md) —— 请假流程与前端页面
- [DDD 项目 README](springboot-ddd-project/README.md) —— 服务划分、分层规范、代码约定
- [DDD 新手指南](springboot-ddd-project/docs/ddd-beginner-guide.md) / [运行与验收手册](springboot-ddd-project/docs/operations.md)
- [AgentScope README](springboot-ai/springboot-agent-scope/README.md) 及 `docs/` 四篇学习文档
- [Harness 学习台 README](springboot-ai/springboot-agent-scope/springboot-agent-scope-harness/README.md) / [Harness 学习指南](springboot-ai/springboot-agent-scope/springboot-agent-scope-harness/docs/harness-learning-guide.md) —— 核心组件 + Harness 17 个知识点逐项详解
- [Spring AI 学习模块 README](springboot-ai/springboot-spring-ai/README.md) —— 五阶段知识问答、会话记忆、持久化、MCP 与可观测性实战
- [Spring AI Alibaba 学习模块 README](springboot-ai/springboot-ai-alibaba-items/README.md) —— SAA 2.1.0.1 + Boot 4.2.0：hello 基础能力与 tcm 中医多智能体教程