# 项目开发约定

本项目是基于 JDK 21 + Spring Boot 3.5.16 的 Maven 多模块学习合集，项目整体知识文档见 `README.md`。以下约定从现有代码提炼，所有模块共同遵守。

## 构建与依赖管理

- 统一使用 JDK 21、Spring Boot 3.5.16（jakarta 命名空间，禁止引入 javax 体系的 Boot 2 依赖）。
- 第三方依赖版本集中在根 pom 的 `<properties>` + `<dependencyManagement>` 管理；子模块引用依赖一律不写 `<version>`。新增第三方依赖时先在根 pom 声明版本。
- `spring-boot-dependencies` BOM 以 `import` 方式引入且必须位于 `dependencyManagement` 末尾；需要覆盖 BOM 版本的依赖（如 hibernate-core、commons-lang3、netty-resolver-dns）必须声明在 BOM 之前（先声明者胜出）。
- 接口文档版本约定：knife4j 4.4.0 传递的 springdoc 2.3.0 与 Boot 3.5.x 不兼容（`/v3/api-docs` 报 `NoSuchMethodError: ControllerAdviceBean.<init>`），根 pom 已用 `springdoc.version=2.8.13` 显式覆盖 `springdoc-openapi-starter-webmvc-ui`，不得回退到 2.3.x；升级 Boot / knife4j 时用 `mvn dependency:tree -Dincludes=org.springdoc` 核对实际解析版本。
- 子工程若自带 `dependencyManagement`（如 `springboot-ddd-project` 的 `springdoc.version`），根 pom 的版本覆盖对其不生效，升级公共依赖版本时必须同步修改子工程的对应属性。
- 内部公共模块（springboot-common、springboot-starter-web、各 starter）的版本随父 pom `${project.version}` 统一演进。
- Lombok 与 Fastjson2（经 `com.alibaba:fastjson` 兼容包）是全局共享依赖，子模块无需重复引入；编译开启 `-parameters`，Lombok 注解处理器已在根 pom 配置。
- 可执行模块配置 spring-boot-maven-plugin 的 `repackage` goal，显式指定 `mainClass` 与 `finalName`，所有可执行模块无例外（含 Springboot-test）；WAR 外置部署模块使用 `ServletInitializer`。
- 重要的版本选型决策（如 starter 与服务端的兼容性）以中文注释直接写在 pom 中。

## 模块与包结构

- 新模块在根 pom `<modules>` 注册，parent 指向 `com.example:springboot-collection-jdk21:1.0`。
- 基础包名为 `com.example.<模块名>`（历史模块存在 `org.example`，不强行迁移）；启动类命名 `XxxApplication`，置于基础包根目录。
- 普通业务模块按分层组织包：`controller` → `service`（接口）→ `service/impl` → `dao` / `mapper` / `repository`；实体放 `entity`，出入参模型放 `model/dto` 与 `model/vo`，配置类放 `config`，工具与枚举放 `common` / `utils` / `enums`，异常放 `exception`。
- DDD 模块（springboot-ddd-project）按四层组织：`interfaces` → `application` → `domain` ← `infrastructure`，依赖方向严格单向；领域层为纯 POJO，禁止依赖 Spring / JPA；持久化对象放 `infrastructure/persistence/po`，仓储接口在 domain、实现在 infrastructure。

## 命名规范

- 类后缀：`XxxController`、`XxxService` / `XxxServiceImpl`、`XxxDao` / `XxxMapper` / `XxxRepository`、`XxxVo` / `XxxDto`。
- DDD 模块后缀：聚合根 / 实体 / 值对象无后缀，应用服务 `ApplicationService`，仓储实现 `RepositoryImpl`，持久化对象 `PO`，转换器 `Converter`，装配器 `Assembler`，命令 `Command`，跨服务传输对象 `DTO`，领域事件 `Event`。
- 常量使用 `static final` 定义，集中放常量类（如 `RocketMqConstant`）或枚举。

## 统一返回与异常处理

- 需要统一返回的 Web 模块依赖 `com.example.web:springboot-starter-web`，由 `ResponseBodyHandler` 自动包装返回体；Controller 显式返回时使用 `ResultBody.success(...)` / `ResultBody.error(...)`。
- 业务异常抛 `BizException`，错误码用枚举实现 `BaseErrorInfoInterface`（参考 `CommonEnum`），不裸抛 RuntimeException、不在 Controller 中吞异常返回魔法值。
- 全局异常由 `GlobalExceptionHandler` / `ValidationExceptionHandle` 统一处理；参数校验使用 Jakarta Validation 注解。

## 编码习惯

- 依赖注入使用字段注入 `@Resource`（`jakarta.annotation.Resource`），与现有代码保持一致。
- 使用 Lombok `@Data` / `@Slf4j` 等简化样板代码；日志走 Slf4j。
- 注释使用中文：类头 Javadoc 说明用途，关键逻辑行内注释；复杂示例模块（RocketMQ、DDD、AgentScope）保持详细中文注释的教学风格。
- JSON 处理使用 Fastjson2（`com.alibaba.fastjson2`）；时间序列化统一 `yyyy-MM-dd HH:mm:ss`、时区 `Asia/Shanghai`。

## 配置文件

- 整个项目的配置文件（包括但不限于 `application.yml`、`application-*.yml`、`.properties`、`.xml`）禁止使用 `${...}` 形式的占位符。
- 禁止环境变量插值、配置属性引用和带默认值的占位符，例如 `${MYSQL_USERNAME:root}`。
- 配置项直接填写明确的实际值，不使用占位符间接读取配置。
- 新增或修改配置后，搜索 `${`，确保没有引入新的占位符。
- 未接入 Nacos Config 的模块，配置（含本地开发凭据）直接写在模块 `src/main/resources` 下的 `application.yml` / `application-{profile}.yml` 里；**禁止 `config/application-local.yml` 这类工程外置配置文件**；不在配置文件中使用 `${...}` 占位符。生产凭据由部署平台密钥管理，不写入仓库。
- 已接入 Nacos Config 的 `springboot-oauth/springboot-oauth-auth`、`springboot-portal`、`springboot-gateway` 使用本地最小引导文件加 `spring.config.import` 显式 data-id，这是项目唯一允许的 `spring.config.import` 例外；不使用 `bootstrap.yml`，不通过占位符拼接 data-id。
- 上述三个模块的本地 `application.yml` 只放应用名、激活 profile、Nacos Config 引导参数和 Nacos Discovery 参数；业务公共配置与 dev 环境配置分别发布到 Nacos，禁止在本地重复保留已迁移的 `application-dev.yml` 覆盖远端值。
- 其他模块的 `application.yml` 只放端口、应用名、`spring.profiles.active` 等公共项；环境差异配置放 `application-dev.yml` / `application-prod.yml`。
- 各模块使用独立端口（见 README 模块总览表），避免同时启动冲突；需要路径隔离的模块配置 `server.servlet.context-path`。

## 本地中间件环境（开发用）

公共中间件部署在本地虚拟机 `172.16.75.105`，各模块 dev 环境统一连接该地址：

| 中间件 | 地址 / 端口 | 用途与说明 |
| --- | --- | --- |
| MySQL | `172.16.75.105:3306` | 业务数据库；oauth 模块使用 `oauth_auth` 库（连接串含 `createDatabaseIfNotExist=true` 自动建库） |
| Redis | `172.16.75.105:6379` | 缓存 / 双 Token / 分布式锁等，默认 database 0 |
| Nacos | 服务端 `172.16.75.105:8848`（gRPC `9848`）；管理平台 `http://172.16.75.105:8080/` | Nacos 3.x，服务注册发现 + 配置中心；门户 / OAuth / 网关使用 `springboot-jdk21` 命名空间（`843357a7-a777-432e-8177-4cd4b695b5fb`）与 `DEFAULT_GROUP` |
| MinIO | `172.16.75.105:9000` | 对象存储（S3 API）；账号 `root` / `12345678`；源码编译安装，常驻 |
| MongoDB | `172.16.75.105:27017` | 7.0.14；认证库 `mongo-test`，账号 `mongo-test` / `123456`；常驻（项目 mongodb 模块当前连 `172.16.75.117`，本机为备用实例） |
| Elasticsearch | `172.16.75.105:9200` | 7.17.20；账号 `elastic` / `abcd@123456`；常驻（项目 elasticsearch 模块当前连 `172.16.75.110`，本机为备用实例） |
| Kibana | `http://172.16.75.105:5601/` | 7.17.20 中文界面；UI 登录 `elastic` / `abcd@123456`；常驻 |
| Logstash | `172.16.75.105:5044`（beats 入口） | 7.17.20；管道 Filebeat → ES 索引 `service-logs-<日期>`；常驻 |
| Filebeat | 采集服务器 `/opt/logs/*.log` | 7.17.20；服务日志落该目录即自动入链；常驻 |
| RocketMQ | NameServer `172.16.75.105:9876`、Broker `10911`、Dashboard `http://172.16.75.105:8180/` | 4.9.6 + Dashboard 1.0.0，无 ACL；**按需启动**（项目 rocketmq 模块当前连 `172.16.75.106`，本机为备用实例） |

### 中间件安装与常驻策略（172.16.75.105）

- 服务器为 Debian 12 **aarch64**、2 核 / 3.8G 内存；中间件统一部署在 `/opt/` 下，systemd 管理；安装包与可复现安装脚本在 `/opt/packages/mw-install.sh`（子命令 `minio|mongo|rocketmq|es`）。
- 安装方式：二进制包解压部署（MongoDB 用 ubuntu2204-arm64 包兼容 Debian 12；ES 用清华 yum 镜像 rpm 解包；RocketMQ 用官方 bin zip）；**MinIO 社区版官方已停发二进制，为源码编译安装**（Go 工具链在 `/opt/go`）。
- 常驻服务：MySQL、Redis、Nacos、MinIO、MongoDB、Elasticsearch、Kibana、Logstash、Filebeat；**RocketMQ 三服务默认停止**（内存不足以全部常驻），需要时 `systemctl start rocketmq-nameserver rocketmq-broker rocketmq-dashboard`，用完 `systemctl stop` 释放内存。
- ELK 扩展（Kibana/Logstash/Filebeat）安装脚本在 `/opt/packages/mw-elk.sh`；配置走 rpm 标准路径 `/etc/{kibana,logstash,filebeat}`，日志采集约定见 `doc/middleware-usage.md`。
- 小内存适配：RocketMQ NameServer 堆 256m / Broker 堆 512m（JDK8 ARM 的 G1 需 `-XX:+UnlockExperimentalVMOptions`）；ES 堆 512m 且用 `/opt/jdk/jdk-17.0.12`（bundled JDK21 在本机 ARM 内核崩溃）；MongoDB WiredTiger 缓存 0.3G。
- 服务器 DNS（172.16.75.2）间歇解析失败，关键镜像域名已固化到 `/etc/hosts`；下载优先华为云 / 清华镜像，GitHub 慢时用 gh-proxy 并与官方包 sha256 比对。

- 连接账号与密码：MySQL / Redis 保存在上述命名空间的 `oauth-auth-service-dev.yml` / `portal-service-dev.yml` / `portal-gateway-dev.yml` 中；Nacos 管理平台为安装默认账号。新增模块接入时直接复用对应远程配置，不另行记录凭据。
- Nacos 3.x 服务端已移除 v1 查询 API（返回 501）；确认服务实例用管理平台或 `GET /nacos/v3/admin/ns/instance/list?serviceName=<服务名>`。
- 以上为本地开发环境信息；生产凭据仍遵守「配置文件」一节约定，不得写入文档或提交 Git。

## 测试

- 项目中不得新增、保留或生成测试代码。
- 所有模块不得存在 `src/test` 目录，不编写单元测试、集成测试或其他测试用例。
- 通过编译、打包、应用启动和实际运行验证功能，不通过测试类验证。
- 常用验证命令：`mvn clean install -DskipTests`（全量）、`mvn clean install -pl <模块> -am -DskipTests`（单模块及依赖）；端到端场景可使用 `springboot-ddd-project/scripts/e2e*.sh`。

## 文档

- 项目整体知识文档维护在根 `README.md`；复杂模块自带模块级 `README.md` 与 `docs/` 学习文档（RocketMQ、Activiti7、DDD、AgentScope），新增重要机制时同步更新对应文档。
- 跨模块公共文档在根 `doc/`：`middleware-usage.md`（中间件连接 / 账号 / 配置示例 / 验证）、`middleware-deployment.md`（服务器安装 / 重装 / 踩坑 / 常驻策略）与 `elk-guide.md`（ELK 新手学习指南）；中间件环境变化（新装 / 换地址 / 改账号）时同步更新这三份文档与本文「本地中间件环境」节。
