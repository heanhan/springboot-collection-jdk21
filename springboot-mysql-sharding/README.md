# Spring Boot 3 + ShardingSphere-JDBC 分库分表学习案例

一个**以学习为目的**的 ShardingSphere-JDBC 完整教程模块：把分库分表及其相关能力拆成 5 个可独立启动、
独立验证的场景，每个场景对应一套物理库和一份规则文件，配合详细中文注释与接口注释，
目标是「点开一个接口，就能在日志里看到一条 SQL 是如何被路由、改写、归并的」。

覆盖能力：

- **分库分表**：2 库 × 2 表、分库键与分表键分离、精准/半精准/范围/全路由四种形态
- **绑定表**：主表与明细表 JOIN 消除笛卡尔积路由
- **广播表**：字典表全分片复制 + 与分片表本地 JOIN 下推
- **分布式主键**：SNOWFLAKE 与 JPA `GenerationType.IDENTITY` 的配合原理
- **自定义分片算法**：SPI 注册 `StandardShardingAlgorithm` / `HintShardingAlgorithm` 三个示例实现
- **Hint 分片**：`HintManager` 指定库/表，含「为什么 standard 策略下 Hint 不生效」的源码级解释
- **分片审计**：`DML_SHARDING_CONDITIONS` 拦截缺分片键的 DML——含 SELECT（`SelectStatement` 是 `DMLStatement` 子类）
- **读写分离**：一写二从、ROUND_ROBIN 轮询、事务读策略 PRIMARY/FIXED/DYNAMIC、强制主库
- **字段加密**：密文列 + MD5 辅助查询列、等值改写、自动解密、LIKE 能力边界
- **影子库**：压测流量按列值整库隔离，并提供直连双库的行数取证接口

> 本文偏「怎么用起来」；**原理、源码依据、坑位清单**在 [docs/shardingsphere-learning-guide.md](docs/shardingsphere-learning-guide.md)。
>
> **读日志前先记住一件事**：`Actual SQL` 的**行数 ≠ 命中的物理节点数**。
> 同一个库里的多张分片表会被 `RouteSQLRewriteEngine` 拼成一条 `... UNION ALL ...` 一次下发，
> 所以「1 库 2 表」只打 1 行日志。带 ORDER BY / LIMIT / JOIN / DISTINCT / FOR UPDATE 时才会逐节点一条。
> 完整规则与实测对照表见 [docs §9.3](docs/shardingsphere-learning-guide.md)，
> 想强制「一行一节点」就临时设 `props.max-union-size-per-datasource: 1`。
>
> 文中所有版本行为均对照本机 Maven 仓库的 **ShardingSphere 5.5.3 sources jar** 核对，不是照搬 4.x 旧教程。

---

## 一、技术栈与版本选型（关键决策）

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 | 与父工程一致 |
| Spring Boot | **3.5.16** | 父 pom `boot-version`，jakarta 命名空间 |
| ShardingSphere-JDBC | **5.5.3** | 版本由根 pom 的 `shardingsphere.version` 统一管理（官方 BOM 的父 POM 未发布到中央仓库，故根 pom 逐个声明特性模块版本） |
| 持久层 | spring-boot-starter-data-jpa（Hibernate 6） | DAO 面向**逻辑表**写 JPQL/派生查询 |
| 数据库 | MySQL 8 @ `172.16.75.105:3306` | 本地开发虚拟机，账号见 `doc/middleware-usage.md`（与规则 YAML 中一致） |
| 连接池 | HikariCP | 规则 YAML 中 `dataSourceClassName` 指定 |
| 接口文档 | knife4j 4.4.0（根 pom 覆盖 springdoc 为 2.8.13） | 遵循项目统一约定 |

### 为什么是这些依赖（缺一不可）

```
shardingsphere-jdbc                        驱动模式内核（ShardingSphereDriver + 规则装载）
shardingsphere-sharding-core               分库分表：算法、路由、改写、归并
shardingsphere-broadcast-core              广播表 !BROADCAST（5.4+ 独立特性）
shardingsphere-readwrite-splitting-core    读写分离
shardingsphere-encrypt-core                字段加密
shardingsphere-shadow-core                 影子库
shardingsphere-parser-sql-engine-mysql     MySQL 方言解析（没有它 SQL 解析不了，一切免谈）
shardingsphere-standalone-mode-repository-jdbc   mode.repository.type: JDBC 的实现
shardingsphere-infra-data-source-pool-hikari     解析 HikariDataSource 的池参数
shardingsphere-infra-url-classpath               支持 jdbc:shardingsphere:classpath:xxx.yaml
shardingsphere-authority-simple                  默认权限规则 ALL_PERMITTED 的 SPI 实现（最容易漏）
```

> **`shardingsphere-authority-simple` 为什么必须显式引入？**
> 驱动模式即使不写 `!AUTHORITY` 规则，也会装配默认权限规则（`privilege type: ALL_PERMITTED`），
> 而 `AllPermittedPrivilegeProvider` 位于 `authority-simple`（`authority-core` 只有规则类）。
> 缺它启动即报 `ServiceProviderNotFoundException: No implementation class load from SPI
> 'org.apache.shardingsphere.authority.spi.PrivilegeProvider' with type 'ALL_PERMITTED'`。
>
> **为什么本模块自带 `dependencyManagement` 把 commons-lang3 抬到 3.18.0？**
> 根 pom 统一锁 3.14.0，而 ShardingSphere 5.5.3 的 `SystemSchemaManager` 调用了
> `org.apache.commons.lang3.Strings`（3.18.0 才有的类），版本低时表现为
> `NoClassDefFoundError: org/apache/commons/lang3/Strings` → 「数据源初始化失败」，
> 报错信息完全指不到 commons-lang3。只在本模块内抬版本，避免影响其他模块。
> 注意：子模块自带 `dependencyManagement` 是项目里的**唯一例外**，也是根 pom
> 「版本集中管理」约定的一个有意偏离，删除这段声明前请先确认根 pom 已升到 3.18+。
>

> **为什么要显式引入特性模块？** 5.5.x 的 `shardingsphere-jdbc` 只打包驱动与内核，
> 各特性模块在其 pom 中是 `test` scope（官方思路是让使用方按需组合、由 Proxy 提供全量特性）。
> 少了哪个特性依赖，启动时对应 `!TAG` 就会报找不到规则/SPI 实现——这是从旧版（5.0 的
> `shardingsphere-jdbc-core` 一把全含）迁移过来最容易踩的坑。
>
> **为什么不用 `shardingsphere-jdbc-core-spring-boot-starter`？** 官方从 5.3.x 起不再发布该 starter，
> Boot 3 场景的标准做法就是驱动模式（改 `driver-class-name` + `url`），零 Java 配置。

### 其他设计决策

| 决策 | 原因 |
| --- | --- |
| `spring.jpa.hibernate.ddl-auto: none` | 分片表的建表必须由 SQL 脚本管理；Hibernate 自动建表只会建出逻辑表名，且无法覆盖各分片 |
| 一个场景一套库 + 一份规则 YAML | 避免特性互相干扰，启动哪个场景就只加载哪个特性，日志干净 |
| 分片表主键不用 AUTO_INCREMENT | 各物理表自增会在逻辑表层面重复；改由 SNOWFLAKE 生成（§5.4） |
| 实体不写 `@OneToMany` 懒加载 | 懒加载的二次 SQL 常不带分片键 → 全分片扫描或被审计拦截；改为显式两次查询 + 内存组装 |
| 读写分离 / 影子库规则末尾补 `!SINGLE` | 这两个规则只描述数据源、**不注册表元数据**；缺 `!SINGLE` 时查询直接抛 `TableNotFoundException`（docs §15.5） |
| 加密场景另配 `tutorial.encrypt.jdbc-url` | 密文列不属于逻辑元数据，走驱动查不到；「取证库里是密文」必须直连物理库（docs §16.2） |
| 演示审计用独立表 `t_travel_invoice` | 5.5.3 的审计对 SELECT 也生效，挂到订单表会让所有「全路由」演示接口报错（docs §11） |
| 启动类显式 `@Import` 全局异常处理器 | `springboot-starter-web` 没有自动装配清单，模块只扫描自己的包；不导入时 `BizException` 变成 HTTP 500（见 §六） |
| 配置文件无 `${...}` 占位符 | 项目硬性约定。注意 ShardingSphere 的行内表达式也用 `${}`，属另一套语法，本模块只在 docs 里讲解 |
| 无测试代码 | 项目约定：通过编译、启动、真实调用接口验证 |

---

## 二、目录结构

```
springboot-mysql-sharding
├── docs/shardingsphere-learning-guide.md   原理 + 源码依据 + 排错 + 自测题（本模块的主教材）
├── scripts/init-sharding-mysql.sh          一键建库建表 + 灌演示数据 + 连通性检查
├── scripts/check-yaml.sh                   用 snakeyaml 2.4 校验全部 YAML（含 `//` 注释检查）
├── sql 脚本（在 resources/sql 下）
│   ├── 01-schema.sql                       5 个场景的全部库表（幂等）
│   └── 02-seed-readwrite.sql               读写分离场景的「来源可辨」数据
└── src/main
    ├── java/com/example/sharding
    │   ├── ShardingApplication.java        启动类（类头有场景 → 规则文件对照表 + @Import 异常处理器）
    │   ├── algorithm/                      3 个自定义分片算法（SPI）
    │   ├── common/                         常量（分片键取值、逻辑表名、演示用户 ID）
    │   ├── config/                         JPA 审计 + 启动自检报告
    │   ├── controller/                     9 个 Controller，一个场景一组接口
    │   ├── dao/                            7 个 JPA Repository（每个查询注释了预期节点数与日志行数）
    │   ├── entity/                         Travel/Order/OrderItem/Comment/Customer/RouteLog/Invoice + BaseEntity
    │   ├── enums/                          TutorialScenario（profile ↔ 规则文件 ↔ 观察点）
    │   ├── model/dto|vo                    出入参
    │   └── service/ + service/impl         业务与演示逻辑
    └── resources
        ├── application.yml                 端口 9090、context-path /sharding、JPA、knife4j
        ├── application-{dev,prod}.yml      环境差异（日志级别等）
        ├── application-{sharding,custom,readwrite,encrypt,shadow}.yml   各场景数据源与规则文件
        ├── sharding/*.yaml                 5 份 ShardingSphere 规则文件
        ├── sql/*.sql                       建表与造数脚本
        └── META-INF/services/org.apache.shardingsphere.sharding.spi.ShardingAlgorithm   SPI 注册
```

---

## 三、环境准备

1. **MySQL 可用**：`172.16.75.105:3306`（本地开发虚拟机）。账号口令见根 `doc/middleware-usage.md`，
   本模块各 `sharding/*.yaml` 里按项目约定直接写了本地开发凭据。
2. **初始化库表**（幂等，只新增不删除）：

   ```bash
   cd springboot-mysql-sharding
   bash scripts/init-sharding-mysql.sh            # 建表 + 灌读写分离演示数据
   bash scripts/init-sharding-mysql.sh --check     # 只检查库表是否齐全
   ```

   本机没有 mysql 客户端时（脚本会明确报错），用 pymysql 执行同样的 SQL：

   ```bash
   python3 - <<'PY'
   import pymysql
   conn = pymysql.connect(host="172.16.75.105", port=3306, user="root",
                          password="abcd@123456", charset="utf8mb4", autocommit=True)
   cur = conn.cursor()
   for path in ("src/main/resources/sql/01-schema.sql", "src/main/resources/sql/02-seed-readwrite.sql"):
       for stmt in filter(None, (s.strip() for s in open(path, encoding="utf-8").read().split(";"))):
           if not stmt.startswith("--"):
               cur.execute(stmt)
   conn.close()
   PY
   ```

   有 mysql 客户端时也可以直接管道执行：

   ```bash
   mysql -h172.16.75.105 -P3306 -uroot -p --no-defaults < src/main/resources/sql/01-schema.sql
   ```

3. **改过任何 YAML 后先自检**（缩进、`!TAG`、误写 `//` 注释都会在这里暴露，而不是等到启动）：

   ```bash
   bash scripts/check-yaml.sh
   ```

4. **编译**：

   ```bash
   mvn clean install -pl springboot-mysql-sharding -am -DskipTests
   ```

---

## 四、启动与验证

统一入口：接口文档 <http://localhost:9090/sharding/doc.html>；场景导览 `GET /sharding/api/tutorial/guide`
（列出 5 个场景各自的推荐接口）。启动完成后 `ShardingTutorialStartupReporter` 会打印当前场景、
规则文件位置，并对数据源做一次 `SELECT 1` 自检，失败时直接告诉你要执行哪个脚本。

> ⚠️ **「启动成功」不代表规则合法**。ShardingSphere 驱动是首次 `getConnection()` 时才解析校验规则的，
> 而 Hibernate 引导阶段会把自己取连接失败降级成一条 `HHH000342` 警告继续启动，于是配置写错的表现是
> 「进程活着 + 所有接口 `code:500`」。判断依据只有一个：看日志里那行
> `数据源自检 : 通过` 还是 `数据源自检 : 失败 —— <原始异常消息>`。实测记录见 docs §3.1。

```bash
# 场景一：分库分表（默认）
mvn spring-boot:run -Dspring-boot.run.profiles=dev,sharding
# 或
java -jar target/springboot-mysql-sharding.jar --spring.profiles.active=dev,sharding
```

> ⚠️ **先停实例，再重新构建**。可执行 jar 里的类是按需加载的，`mvn clean` 会删掉正在运行的那个文件，
> 之后凡是没加载过的类都读不到——实测表现是「普通请求照样 200，一旦走到错误分支就抛
> `NoClassDefFoundError: ch/qos/logback/classic/spi/ThrowableProxy` 或请求挂住」。
> 想边跑边改，就把运行副本和构建产物分开：`cp target/springboot-mysql-sharding.jar /tmp/ && java -jar /tmp/springboot-mysql-sharding.jar …`。
> 详见 docs §19 排错速查表。

| 场景 | Profile | 规则文件 | 一句话验证 |
| --- | --- | --- | --- |
| 分库分表 | `sharding` | `sharding/sharding-rule.yaml` | `POST /api/order/create` 后看日志 `Actual SQL` 落在哪个库哪张表；`GET /api/invoice/audit-compare` 看分片审计 |
| 自定义算法 | `custom` | `sharding/custom-sharding-rule.yaml` | `POST /api/comment/seed` 造数后，`GET /api/comment/preview` 复算落点，与 `/precise`、`/range` 的日志对照 |
| 读写分离 | `readwrite` | `sharding/readwrite-splitting-rule.yaml` | 先跑 `02-seed-readwrite.sql`，再连调 `GET /api/readwrite/read-twice` 看 remark 轮转（必须非事务读，见 docs §15.6） |
| 字段加密 | `encrypt` | `sharding/encrypt-rule.yaml` | `POST /api/customer/create` 提交后调 `GET /api/customer/detail?id=`，`cipherPreview` 显示库里只有密文 |
| 影子库 | `shadow` | `sharding/shadow-rule.yaml` | `POST /api/shadow/create?userId=9001&stressTag=1`（带订单 body）后 `GET /api/shadow/verify` 看影子库行数增加 |

> 场景之间靠 profile 隔离，**同一时刻只能启动一个场景**（每个 profile 指向不同的规则文件与库）。
> 换场景就换 `--spring.profiles.active=dev,{场景}` 重启。

### 场景一推荐操作顺序（最能建立直觉）

括号里标注的是「命中节点数 / `Actual SQL` 日志行数」，两者不等是正常现象，原因见开头那段提示与 docs §9.3。

```bash
BASE=http://localhost:9090/sharding

# 0. 灌演示线路（固定 ID 1/2/3，幂等）。订单种子数据与 join/travel 依赖它，建议最先调用
curl -XPOST "$BASE/api/travel/seed"
#    广播写：(3 节点 × 2 库) / 6 行日志

# 1. 手写一条广播表写入，看清「写才广播」
curl -XPOST "$BASE/api/travel/save" -H 'Content-Type: application/json' \
     -d '{"travelName":"呼伦贝尔草原6日","destination":"呼伦贝尔","days":6,"price":2990.00,"status":"ON_SALE"}'
#    (2 / 2)，数据源名是 ds_0 / ds_1（`sharding_ds_0` 是 MySQL 库名，不是逻辑数据源名）
curl "$BASE/api/travel/list"     # 读：(1 / 1)，多次调用会在 ds_0、ds_1 之间轮转

# 2. 造订单演示数据：4 个用户 × 2 单，返回体是 {订单ID : 落点}
curl -XPOST "$BASE/api/order/seed"
#    演示用户固定为 1 / 2 / 3 / -4（ShardingTutorialConstant），它们只落进 ds_0 与 ds_1；
#    传 userId=1001 这类不存在的用户，接口会返回空列表而不是报错

# 3. 精准路由：分库键 + 分表键 → (1 / 1)，orderId 用第 2 步返回的 key
curl "$BASE/api/order/detail?userId=1&orderId=替换成真实id"
# 4. 只带分库键 → (2 / 1)，同库两张表被拼成一条 UNION ALL
curl "$BASE/api/order/user/1"
# 5. 无分片键 → (4 / 2)，每库一条 UNION ALL
curl "$BASE/api/order/status/PAID"
# 6. 非分片键的范围查询也是全路由（travel_date 不是分片键，这正是要演示的反面案例）
curl "$BASE/api/order/range?begin=2025-01-01&end=2026-12-31"
# 7. 绑定表 JOIN（JOIN 不参与合并，每分片一条）与分片表 JOIN 广播表
curl "$BASE/api/order/join/items?userId=1"
curl "$BASE/api/order/join/travel?userId=1"
# 8. 跨分片分页：数据 SQL 每节点一条，配套的 COUNT SQL 每库一条
curl -XPOST "$BASE/api/order/page" -H 'Content-Type: application/json' -d '{"userId":1,"pageNum":1,"pageSize":5}'
curl -XPOST "$BASE/api/order/page" -H 'Content-Type: application/json' -d '{"pageNum":1,"pageSize":5}'
# 9. 聚合归并（带键 vs 全分片 GROUP BY + ORDER BY）
curl "$BASE/api/order/statistics?userId=1"
curl "$BASE/api/order/group"
# 10. 带分片键的更新是 PUT + query 参数
curl -XPUT "$BASE/api/order/status?userId=1&orderId=替换成真实id&orderStatus=PAID"
# 11. 路由预览：Java 侧复算落点，与日志对照
curl "$BASE/api/order/preview?userId=1&orderId=替换成真实id"
# 12. Hint 分片（专用表 t_travel_route_log，库表策略都是 hint；入参是 query 参数，不是 JSON）
curl -XPOST "$BASE/api/route-log/precise?traceId=trace-demo-1&logContent=hint%E6%8C%87%E5%AE%9A%E5%BA%93%E8%A1%A8&databaseName=ds_1&tableIndex=1"
curl -XPOST "$BASE/api/route-log/database-only?traceId=trace-demo-2&logContent=%E5%8F%AA%E6%8C%87%E5%AE%9A%E5%BA%93&databaseName=ds_0"
curl "$BASE/api/route-log/list?traceId=trace-demo-1"     # 无分片键读 → 全路由（该表未配审计）
# 13. 分片审计对照：发票表带审计，订单表故意不带
curl -XPOST "$BASE/api/invoice/create" -H 'Content-Type: application/json' \
     -d '{"userId":1,"orderId":0,"invoiceTitle":"示例公司","taxNo":"91310000MA1FL0AB3C","amount":100.00}'
curl "$BASE/api/invoice/audit-compare"                   # 一次被拦、一次内联 Hint 放行
curl "$BASE/api/invoice/user/1"
```

---

## 五、五个场景要点

### 5.1 分库分表 + 绑定表 + 广播表 + 审计（`sharding`）

```yaml
t_travel_order:            # 主表：故意「不配」auditStrategy，否则全路由演示接口会全部报错
  actualDataNodes: ds_0.t_travel_order_0,ds_0.t_travel_order_1,ds_1.t_travel_order_0,ds_1.t_travel_order_1
  databaseStrategy: { standard: { shardingColumn: user_id, shardingAlgorithmName: database_abs_mod } }   # type: ABS_MOD（SPI 自定义）
  tableStrategy:    { standard: { shardingColumn: id,      shardingAlgorithmName: order_abs_mod } }      # type: CLASS_BASED（内置包装器）
  keyGenerateStrategy: { column: id, keyGeneratorName: snowflake }

t_travel_invoice:          # 发票表：分片方式同上，专门用来挂审计
  auditStrategy: { auditorNames: [dml_sharding_conditions], allowHintDisable: true }
  tableStrategy: { standard: { shardingColumn: id, shardingAlgorithmName: invoice_abs_mod } }            # type: ABS_MOD
```

- 分库键 `user_id`、分表键 `id` **故意分离**，用来演示「只带一个键时裁剪掉一半节点」的真实效果。
- ⚠️ 分片算法**不是**内置 `MOD`：5.5.3 的 `ShardingRule.checkManualShardingAlgorithm()` 禁止
  `tables:` 段引用实现了 `ShardingAutoTableAlgorithm` 的算法（MOD / HASH_MOD / AUTO_INTERVAL /
  VOLUME_RANGE / BOUNDARY_RANGE 都属于此类），照抄官方示例第一次连库就会报错。
  本场景用自定义 `ABS_MOD`（SPI 注册）与内置 `CLASS_BASED`（按类名反射）两种等价装配方式各演示一遍，推导过程见 docs §7.3。
- `bindingTables` 让订单与明细的 JOIN 不再做笛卡尔积路由；注意绑定要求**算法配置严格同构**
  （type + props 都相等，不是行为相似），否则抛 `InvalidBindingTablesException`，见 docs §10.1。
  ⚠️ 这两类规则错误在 JPA 下**都不会让启动失败**：异常被 Hibernate 的元数据探测降级成
  `HHH000342` 警告，进程照常起来、接口全部 `code:500`，判断依据是 `ShardingTutorialStartupReporter`
  的「数据源自检」日志（实测记录见 docs §3.1）。改完规则别只看「启动成功」。
- `!BROADCAST` 的 `t_travel` 写操作下发到所有分片，因此主键由应用侧雪花生成（见 `TravelServiceImpl`）；
  读只落一个库且会轮转。
- 审计挂在 `t_travel_invoice` 而不是订单表：`SelectStatement` 属于 `DMLStatement`，
  审计对 SELECT 同样生效，挂上去会让 `/status/{s}`、`/range` 这类演示接口全部报错（docs §11）。
- 未使用行内表达式（`${0..1}`），改为逐个枚举 `actualDataNodes`——原因见 docs §6。

### 5.2 自定义分片算法（`custom`）

- `USER_ID_ABS_MOD_DB`（Standard）：绝对值取余分库，用来对比内置 `MOD` 的欧几里得取模差异。
- `COMMENT_MONTH_TABLE`（Standard）：按 `comment_date` 的 `yyyyMM` 落月表，range 分支逐月裁剪。
- `TABLE_INDEX_FROM_HINT`（Hint）：把 Hint 值映射为分表下标。
- 三步接入：实现接口 → 写 `getType()` → 在 `META-INF/services/...ShardingAlgorithm` 登记 → YAML 引用。
- 对比项：同样的日期分表，用内置 `INTERVAL` 或 `CLASS_BASED` 也能实现，YAML 注释里给了配置。
- 实测日志行数（2 库 × 3 月表，2026-12-08）：`/preview` 0 行（纯应用侧复算，不经过驱动）；
  `/precise` 1 节点 1 行；`/range` 跨两月 → 2 节点 1 行（同库合并）；`/user/{id}` 3 节点 1 行；
  `/travel/{id}` 6 节点 2 行；`/avg-score` 3 节点 1 行且返回**加权**平均值。明细见 docs §9.3。

### 5.3 读写分离（`readwrite`）

- 一写二从 + `ROUND_ROBIN`（选轮询是为了让「负载均衡生效」肉眼可见）。
  实测：`GET /api/readwrite/read-twice` 打印 2 行 `Actual SQL`，数据源依次是
  `rw_slave_0` → `rw_slave_1`；`/read-in-transaction` 与 `/read-force-master` 各 1 行且都是 `rw_master`；
  `/strategy-comparison` 是纯文案对比，0 行 SQL（docs §15.6）。
- `transactionalReadQueryStrategy: PRIMARY`：事务内的 SELECT 走主库，规避主从延迟。
- 三种强制主库手段：`HintManager#setWriteRouteOnly`、`setDataSourceName`、SQL 注释 Hint。
- ⚠️ 本场景三个库**没有配置真实主从复制**，所以必须先执行 `sql/02-seed-readwrite.sql`
  给三个库分别灌入 `remark` 标明来源的行，否则从库永远查不到数据。这是教学环境妥协，docs §15.4 有说明。
- ⚠️ 观察轮询**必须用非事务读**：`ReadwriteSplittingDataSourceRouter` 的判定条件是
  `connectionContext.getTransactionContext().isInTransaction()`，而 Spring Data 的
  `SimpleJpaRepository` 查询方法自带 `@Transactional(readOnly = true)`，会被
  `transactionalReadQueryStrategy: PRIMARY` 拉回主库，`ROUND_ROBIN` 永远轮不到从库。
  所以 `ReadWriteSplittingServiceImpl` 用 `EntityManager` 裸查来演示读负载均衡，见 docs §15.6。
- ⚠️ 规则文件除 `!READWRITE_SPLITTING` 外还得叠加 `!SINGLE`（`tables: ["*.*"]`）：
  `rw_master/rw_slave_*` 会被聚合成一个逻辑库，但表元数据要靠 `SINGLE` 规则扫描。
  缺这段时应用**照常启动、数据源自检也通过**（自检只跑 `SELECT 1`，不引用表），
  直到第一条碰 `t_travel_order` 的 SQL 才抛 `TableNotFoundException: Table or view 't_travel_order' does not exist.`，
  且此时日志里没有 Logic/Actual SQL，见 docs §15.5、§3.1。


### 5.4 分布式主键（贯穿场景一/二）

- 规则：`keyGenerators: snowflake: { type: SNOWFLAKE }` + `keyGenerateStrategy.column: id`。
- 实体：`@GeneratedValue(strategy = IDENTITY)`——两者不矛盾：Hibernate 省略主键列并回读 generated keys，
  ShardingSphere 补写雪花 ID 并把它伪装成 generated keys 返回。
- 兜底哨兵：`TravelOrderServiceImpl#create` 里判空抛 `BizException`，一旦有人改掉生成策略会立刻暴露。

### 5.5 字段加密（`encrypt`）

```yaml
- !ENCRYPT
  tables:
    t_travel_customer:
      columns:
        phone:
          cipher:       { name: phone_cipher,   encryptorName: aes_encryptor }
          assistedQuery:{ name: phone_assisted, encryptorName: md5_assisted }
```

- 逻辑列 `phone` 在物理表里**不存在**；库里只有 `*_cipher` 与 `*_assisted`。
- 等值查询自动改写（有辅助列时优先走摘要列），**结果自动解密**（`EncryptMergedResult`）。
- `LIKE` 直接抛 `MissingMatchedEncryptQueryAlgorithmException`——`/api/customer/like-demo` 专门演示这一点
  （`SQLState=HY000`、vendor code `21005`，外层被 JPA 包成 `JpaSystemException`，且日志里没有 Logic/Actual SQL）。
  要支持 LIKE 需要同时满足「列配了 `likeQuery` 衍生列」且「所选算法的 `EncryptAlgorithmMetaData.supportLike=true`」，
  5.5.3 只注册了 `AESEncryptAlgorithm` 与 `MD5AssistedEncryptAlgorithm` 两个加密器，且都默认 `supportLike=false`。
- **看密文只能绕开驱动直连**：`*_cipher` / `*_assisted` 不在逻辑元数据里，用 `jdbc:shardingsphere:` 连接查它们会报
  `ColumnNotFoundException: Unknown column 'real_name_cipher' in 'field list'.`（文案长得像 MySQL 1054 缺列，容易误判；
  把 `tutorial.encrypt.jdbc-url` 临时换成驱动地址复现，出参见 docs §16.2）。
  所以密文快照由 `TravelCustomerServiceImpl#fillCipherSnapshot` 用 `DriverManager` 直连读取，
  连接串来自 `application-encrypt.yml` 的 `tutorial.encrypt.jdbc-url`，见 docs §16.2。
  直连必须发生在**事务提交之后**才读得到行：`POST /api/customer/create` 自己的返回体里
  `cipherPreview` 只有 `_note`，要看密文请调 `GET /api/customer/detail?id=`（返回四列密文 + `_source`）。
- 密钥是学习用示例值，生产应由 KMS 下发，真实密钥不得提交仓库。

### 5.6 影子库（`shadow`）

- `!SHADOW` 的映射是「生产库 → 影子库」整库切换（5.5 已移除旧的影子表前缀写法）。
- 判定：`VALUE_MATCH` + `column: stress_tag, value: "1", operation: insert`。
- 因为只判定 INSERT，压测数据**查不到**（读永远走生产库），所以提供 `/api/shadow/verify` 直连双库数行数取证；
  两组直连串来自 `application-shadow.yml` 的 `tutorial.shadow.production-url` / `shadow-url`。
- 实测（2026-12-08）：`create?userId=9001&stressTag=0` → `Actual SQL: ds_prod`；`create?userId=9001&stressTag=1` → `Actual SQL: ds_shadow`
  （表名不变，整条 SQL 换库）；`list` 恒为 `ds_prod`，两库各有一行 id=2 时只返回生产库那条；
  `verify` 的 `Logic`/`Actual` 都是 0 行——直连不经过驱动，这本身就是「绕开 ShardingSphere」的证据（docs §17.3）。
- `create` 的 `userId` 与 `stressTag` 都是必传 query 参数（缺 `userId` 实测返回 400 + `"detail":"Required parameter 'userId' is not present."`，
  且这类参数级错误由 `ResponseEntityExceptionHandler` 渲染成 `ProblemDetail`，**不走 `ResultBody`**）；
  请求体里的 `travelId` / `travelDate` 也不能省，DDL 中是 `NOT NULL`。完整 curl 见 docs §17.3。
- ⚠️ `tables[*].dataSourceNames` 填的是 `!SHADOW` 里 `dataSources:` 定义的**映射组名**
  （本模块为 `travel_shadow_group`），不是生产数据源名 `ds_prod`。填错时首次取连接即报
  `ShadowDataSourceMappingNotFoundException: No available shadow data sources mappings in shadow table 't_travel_order'.`
  这个坑由 `ShadowRuleConfigurationChecker` 校验，见 docs §17.1。
- ⚠️ 和读写分离一样需要叠加 `!SINGLE` 让影子库的表进入元数据（实测：删掉后 `/api/shadow/list` 报
  `Table or view 't_travel_order' does not exist.`，但 `/api/shadow/verify` 因为直连仍返回 200），原因见 docs §15.5。


---

## 六、接口一览

| Controller | 前缀 | 场景 | 说明 |
| --- | --- | --- | --- |
| `TravelController` | `/api/travel` | sharding | 广播表增删改查（写操作会下发到所有分片） |
| `TravelOrderController` | `/api/order` | sharding | 分库分表主战场：四种路由形态、分页、聚合、绑定表 JOIN、审计通过的更新 |
| `TravelInvoiceController` | `/api/invoice` | sharding | 分片审计对照：`create`（带分库键放行）、`user/{userId}`、`audit-compare`（无分片键被拦 vs Hint 关闭审计） |
| `TravelRouteLogController` | `/api/route-log` | sharding | Hint 分片：指定库+表 / 仅指定库 / 不设 Hint 的对照 |
| `TravelCommentController` | `/api/comment` | custom | 自定义按月分表：等值、逐月裁剪的范围、全路由、落点预览、按月聚合 AVG |
| `ReadWriteSplittingController` | `/api/readwrite` | readwrite | 写主库、两次读观察轮询、事务内读、强制主库、策略对比 |
| `TravelCustomerController` | `/api/customer` | encrypt | 明文入参密文落库、密文快照、辅助列等值、LIKE 失效 |
| `ShadowController` | `/api/shadow` | shadow | 正常/压测流量写入、生产库查询、直连双库验证 |
| `TutorialGuideController` | `/api/tutorial` | 全部 | 场景清单与当前场景推荐接口 |

所有接口都受统一返回体包装（`springboot-starter-web` 的 `ResponseBodyHandler`），出参形如
`{"code":200, "message":"操作成功", "result":...}`——载荷字段名是 **`result`**，不是 `data`。

> ⚠️ 异常也能走通这个返回体，前提是启动类显式导入了处理器：
> `ShardingApplication` 上有 `@Import(value = {GlobalExceptionHandler.class, ValidationExceptionHandle.class})`。
> `springboot-starter-web` 只有 `@Configuration` 类、没有 `AutoConfiguration.imports` 文件，
> 而本类只扫描 `com.example.sharding` 包，`com.example.web` 下的 `@RestControllerAdvice` 不会被发现。
> 去掉这行 `@Import` 后，抛 `BizException` 会变成 HTTP 500 + Spring 默认错误体（`timestamp/status/error/path`，无 `code`）。
> 各处理器的返回码（读 `springboot-common-starter` 源码确认）：
>
> | 异常 | HTTP | `code` |
> | --- | --- | --- |
> | `BizException`（只带文案，无错误码） | 200 | `101`（`CommonEnum.FAILED` 兜底） |
> | `MethodArgumentTypeMismatchException`、`NumberFormatException`、`IllegalArgumentException` | 200 | `106` |
> | `@Valid` 校验失败（`MethodArgumentNotValidException` 等） | **400** | `-1` |
> | 其他未捕获 `Exception` | 200 | `500` |


---

## 七、学习文档

| 文档 | 内容 |
| --- | --- |
| [docs/shardingsphere-learning-guide.md](docs/shardingsphere-learning-guide.md) | 21 章：接入方式与选型、规则文件解剖、术语与拓扑矩阵、分片算法体系、行内表达式语法、内置算法 props 全表、自定义算法、路由源码级分支（**§9.3 命中节点数 ≠ Actual SQL 日志行数**）、绑定/广播表（含 `ShardingRuleChecker` 的启动期同构校验）、审计、归并与深分页、分布式主键、Hint（含 SQL 注释 Hint 全量 key）、读写分离决策顺序（**§15.5 `!SINGLE` 与表元数据、§15.6 为什么轮询看不到**）、加密能力边界、影子库（含映射组名校验）、进阶专题、**排错速查表**、**自测题**、概念↔文件↔接口索引 |
| [scripts/check-yaml.sh](scripts/check-yaml.sh) | 规则 YAML 语法守卫：用 snakeyaml 逐个 `loadAll` 解析 `src/main/resources` 下的 13 个配置文件，并检查 YAML 里不能出现的 `//` 注释。改完规则先跑它，能提前抓出缩进与 tag 写法错误 |

建议路径：先按本文 §三 §四 跑通场景一 → 读 docs §9（尤其 §9.3）§12 §13 理解日志 → 再按场景顺序推进 → 最后用 docs §20 自测。

---

## 八、已知边界

- 未引入分布式事务（XA / Seata）。多库写入默认**不具备**跨库原子性，本模块通过「同分片写 + 应用层顺序」规避，
  这是刻意保留的认知点，不是遗漏，见 docs §18.1。
- 未使用 ShardingSphere-Proxy 与 DistSQL；规则全部来自 classpath YAML（`Standalone` 模式）。
- 读写分离未配置真实 MySQL 主从复制（原因见 §5.3 注意事项）。
- **加密与影子库的取证接口需要第二条数据库连接**：密文列、影子库行数都无法通过
  `jdbc:shardingsphere:` 连接读到（前者不在逻辑元数据里，后者读永远走生产库），
  因此 `application-encrypt.yml` / `application-shadow.yml` 额外配了 `tutorial.*` 直连串。
  这不是「绕过分片」的技巧演示，而是这两个特性的固有能力边界。
- 只配 `!READWRITE_SPLITTING` 或只配 `!SHADOW` 的规则文件必须叠加 `!SINGLE`，否则表不进元数据（§5.3、§5.6）。
- 日志里的 `Actual SQL` 行数不等于命中节点数：同一数据源的多张分片表会被 `RouteSQLRewriteEngine`
  合并成一条 `UNION ALL`（§5.1、docs §9.3）。想按节点逐条观察，把 `max-union-size-per-datasource: 1` 加进 `props`，
  仅用于学习，生产不要这样配。
- 未演示弹性扩容 / 在线数据迁移：`RESHARDING` 流程需要 Proxy + DistSQL + 元数据中心，超出入门范围（docs §18.2 说明了心智模型）。
- 密钥、口令等凭据遵循项目约定：本地开发值写在配置里，真实生产密钥通过部署平台注入，不入仓库。

