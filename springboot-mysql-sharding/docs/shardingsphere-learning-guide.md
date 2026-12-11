# ShardingSphere-JDBC 分库分表学习指南

> 本文是 `springboot-mysql-sharding` 模块的学习主线。所有结论均对照本机 Maven 仓库中的
> **ShardingSphere 5.5.3 sources jar 源码**核对过（引用的类名可在 IDE 里直接跳转验证），
> 与网上基于 4.x / 5.0 的旧教程不一致时，以本文为准。
>
> 阅读顺序建议：第 1～4 节建立整体认知 → 第 5～9 节吃透分片 → 第 10～13 节看四个进阶特性
> → 第 14～16 节用于排错与自测。每节末尾的「本模块对应位置」给出可以直接点接口验证的代码路径。

---

## 目录

1. [ShardingSphere 是什么，我该选哪种形态](#1-shardingsphere-是什么我该选哪种形态)
2. [驱动模式接入：应用只认识一个 JDBC 驱动](#2-驱动模式接入应用只认识一个-jdbc-驱动)
3. [规则文件的五段结构](#3-规则文件的五段结构)
4. [核心术语与本模块的拓扑矩阵](#4-核心术语与本模块的拓扑矩阵)
5. [分片算法体系](#5-分片算法体系)
6. [行内表达式（Groovy）语法详解](#6-行内表达式groovy语法详解)
7. [内置算法清单与 props](#7-内置算法清单与-props)
8. [自定义分片算法：三步接入 + 本模块四个实现](#8-自定义分片算法三步接入--本模块四个实现)
9. [路由：一条 SQL 是怎么被决定打到哪个库哪张表的](#9-路由一条-sql-是怎么被决定打到哪个库哪张表的)
10. [绑定表与广播表](#10-绑定表与广播表)
11. [分片审计](#11-分片审计)
12. [归并：跨分片 ORDER BY / GROUP BY 分页](#12-归并跨分片-order-by--group-by--分页)
13. [分布式主键](#13-分布式主键)
14. [Hint 分片：HintManager 与 SQL 注释 Hint](#14-hint-分片hintmanager-与-sql-注释-hint)
15. [读写分离](#15-读写分离)
16. [数据加密](#16-数据加密)
17. [影子库（全链路压测）](#17-影子库全链路压测)
18. [进阶专题：本模块未实现但必须知道的机制](#18-进阶专题本模块未实现但必须知道的机制)
19. [排错速查表](#19-排错速查表)
20. [自测题](#20-自测题)
21. [概念 → 文件 → 接口 索引](#21-概念--文件--接口-索引)

---

## 1. ShardingSphere 是什么，我该选哪种形态

ShardingSphere 不是「一个分库分表中间件」，而是一个**数据库生态项目**，与分片相关的能力有三种交付形态：

| 形态 | 接入方式 | 是否需要改代码 | 谁解析 SQL | 适用场景 |
|---|---|---|---|---|
| **ShardingSphere-JDBC** | 替换 JDBC 驱动 / 数据源 | 需要引入依赖并配规则 | 应用进程内 | Java 应用，追求零额外部署、性能最高（本模块采用） |
| **ShardingSphere-Proxy** | 伪装成 MySQL 服务端 | 应用完全无感 | 独立 Proxy 进程 | 多语言、DBA 需要独立管控、需要 DistSQL 运维 |
| **Operator / Sidecar** | K8s CRD | 无感 | 独立容器 | 云原生弹性场景 |

三者共用同一套「内核」（解析 → 路由 → 改写 → 执行 → 归并）与同一套规则模型，
差别只在**接入位置**。因此本模块学到的规则配置、路由结论，换成 Proxy 后同样成立。

> 选型经验：单语言（Java）+ 已有 Spring Boot 应用 → JDBC 模式；需要给 Python/Go/BI 报表等非 Java
> 客户端共用分片规则 → Proxy。生产中两者混用很常见，但**必须保证两套实例的规则一致**，
> 通常靠 Cluster 模式（同一个元数据中心，如 PostgreSQL / ZooKeeper）来同步。

另外要区分：**分库分表只是 ShardingSphere 的一个特性**。同一份规则文件里可以同时叠加
读写分离、数据加密、影子库、联邦查询等特性，本模块的五个场景就是把这些特性拆开来逐个演示。

---

## 2. 驱动模式接入：应用只认识一个 JDBC 驱动

传统 Spring Boot 数据源配置长这样（**驱动模式里看不到这些**）：

```yaml
spring:
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://host:3306/demo
```

ShardingSphere-JDBC 的驱动模式把它换成一个「假 MySQL」：

```yaml
# application-sharding.yml（本模块真实内容）
spring:
  datasource:
    driver-class-name: org.apache.shardingsphere.driver.ShardingSphereDriver
    url: jdbc:shardingsphere:classpath:sharding/sharding-rule.yaml
```

关键理解：

- `jdbc:shardingsphere:classpath:xxx.yaml` 不是数据库地址，而是**规则文件的类路径位置**。
  驱动启动时读取该 YAML，据此**自己创建并持有若干个真实数据源**（本模块用 HikariCP）。
- 因此 `spring.datasource` 上看不到 MySQL 地址、账号、密码——它们都在规则 YAML 的 `dataSources` 段里。
- 应用拿到的 `DataSource` / `Connection` / `PreparedStatement` 都是 ShardingSphere 的代理实现，
  一个逻辑连接背后可能对应多个真实物理连接。
- 与 Spring 的集成点**只有 DataSource**。JPA / MyBatis / JdbcTemplate 都照常使用，不需要为 ShardingSphere 改任何 DAO 代码。

本模块刻意用「一个 Spring Profile = 一个场景 = 一份规则文件」的结构：

| Profile | 规则文件 | 演示能力 |
|---|---|---|
| `sharding` | `sharding/sharding-rule.yaml` | 分库 + 分表 + 绑定表 + 广播表 + 分布式主键 + Hint 分片 + 分片审计 |
| `custom` | `sharding/custom-sharding-rule.yaml` | SPI 自定义分片算法 |
| `readwrite` | `sharding/readwrite-splitting-rule.yaml` | 一写二从 + 负载均衡 + 事务读策略 |
| `encrypt` | `sharding/encrypt-rule.yaml` | 字段加密（密文列 / 辅助查询列） |
| `shadow` | `sharding/shadow-rule.yaml` | 影子库（压测流量整库隔离） |

启动时叠加环境 profile，例如 `--spring.profiles.active=dev,readwrite`。
每个场景连的是**不同的物理库**，所以可以单独启动、单独验证，互不干扰。

> 另一种接入方式是「数据源模式」（Java Config 构造 `ShardingSphereDataSource`，或用已废弃的
> `shardingsphere-jdbc-core-spring-boot-starter`）。学习阶段推荐驱动模式：规则集中在一个 YAML 里，
> 改一行重启即可验证，比散落在 Java 配置类中更容易建立整体感。

**本模块对应位置**：`src/main/resources/application.yml`、`application-{场景}.yml`、
`ShardingApplication` 类头注释、`config/ShardingTutorialStartupReporter`（启动后打印当前场景并做一次 `SELECT 1` 连通性自检）。

---

## 3. 规则文件的五段结构

5.5.x 驱动模式的规则文件固定由五段组成（顺序无关，但缺 `dataSources` 会让数据源根本建不起来，
首次取连接即报错——错误暴露的时机见 §3.1）：

```yaml
databaseName: sharding_tutorial   # ① 逻辑库名：仅用于日志/元数据标识，与物理库名无关
mode:                             # ② 运行模式
  type: Standalone                #    Standalone 单机（元数据存内置 H2，重启即失效）
  repository:
    type: JDBC
dataSources:                      # ③ 真实数据源集合：key 就是规则里引用的「分库名」
  ds_0:
    dataSourceClassName: com.zaxxer.hikari.HikariDataSource
    driverClassName: com.mysql.cj.jdbc.Driver
    jdbcUrl: jdbc:mysql://...:3306/sharding_ds_0?...
    username: ...                 # 本模块是本地开发库，按项目约定直接写实际值
    password: ...
rules:                            # ④ 特性规则列表，一个 ! 标签 = 一个特性，可叠加
  - !SHARDING
    ...
  - !BROADCAST
    ...
props:                            # ⑤ 全局参数
  sql-show: true                  #    打印 Logic SQL / Actual SQL，学习路由的第一工具
```

要点：

- `dataSources` 的 key（`ds_0`）**必须**和分片规则里 `actualDataNodes` 引用的数据源名一致；
  它不是物理库名，只是逻辑别名（本模块恰好让 `ds_0` 对应 `sharding_ds_0` 库，便于对照）。
- `rules` 是列表，可以同时出现 `!SHARDING`、`!READWRITE_SPLITTING`、`!ENCRYPT`、`!SHADOW`、`!BROADCAST`。
  本模块为了「一个场景只看一个特性」把它们拆到不同文件，真实项目通常写在一起。
- `props.sql-show: true` 的性能代价是日志量，生产环境务必关闭。
- `mode.type: Cluster` 时才会用到元数据中心；学习阶段 `Standalone` 足够，
  但要清楚它的元数据（如 `!DISTSQL` 改过的规则）不持久化到远端，重启回滚到 YAML。

**本模块对应位置**：五份 `src/main/resources/sharding/*.yaml` 的文件头注释逐段解释了这五部分。

### 3.1 规则写错时，异常在什么时候暴露（重要，影响所有排错直觉）

直觉上「规则非法 → 应用启动失败」，但**在 JPA / Hibernate 环境下不一定**。
驱动模式的规则是在**第一次 `getConnection()`** 时才解析、校验并建池的，而本模块第一个要连接的
是 Hibernate 的元数据探测（`JdbcEnvironmentInitiator`），它把取连接失败当作可降级事件处理：

```
WARN  o.h.e.j.e.i.JdbcEnvironmentInitiator : HHH000342: Could not obtain connection to query metadata
      com.zaxxer.hikari.pool.HikariPool$PoolInitializationException: Failed to initialize pool: <规则校验的原始消息>
      Caused by: org.apache.shardingsphere.*.XxxException: ...
INFO  ... Started ShardingApplication in 5.1 seconds      ← 启动「成功」了
ERROR ... ShardingTutorialStartupReporter : 数据源自检 : 失败 —— Failed to initialize pool: <原始消息>
```

于是症状变成「**应用起来了，但所有接口都是 `code:500`**」。本模块用四种非法配置实测过这条路径：

| 故意写错 | 抛出的原始异常（`Failed to initialize pool:` 后面的就是它） |
|---|---|
| 明细表分表算法换成不同 `type`（破坏绑定同构） | `InvalidBindingTablesException: Invalid binding table configuration.` |
| 影子表 `dataSourceNames` 写成生产数据源名 | `ShadowDataSourceMappingNotFoundException: No available shadow data sources mappings in shadow table 't_travel_order'.` |
| 手工 `tables:` 规则里用自动分表算法 `type: MOD` | `AlgorithmInitializationException: Algorithm 'ModShardingAlgorithm' initialization failed, reason is: `t_travel_order` tables sharding configuration can not use auto sharding algorithm.` |
| 影子算法 `operation` 写成 `write`（§17.2） | `AlgorithmInitializationException: Algorithm 'ColumnValueMatchedShadowAlgorithm' initialization failed, reason is: Column shadow algorithm operation must be one of [select, insert, update, delete].` |

四条的请求侧表现分两种，都属于「JPA 拿不到连接」，只是外层包装不同：

```
{"code":500,"message":"报错的服务: ... ,错误详情: Could not open JPA EntityManager for transaction"}          # 绑定 / 影子映射组 / 影子 operation
{"code":500,"message":"报错的服务: ... ,错误详情: Failed to initialize pool: Algorithm 'ModShardingAlgorithm' …"} # 分表算法非法
```

要点：

- **判断规则是否合法，别看进程在不在，要看 `ShardingTutorialStartupReporter` 的「数据源自检」日志**
  （它是 `ApplicationRunner`，显式 `dataSource.getConnection()` 并捕获异常打印）。这就是本模块加这个自检的原因。
- 这条路径不是普适规律：谁先要连接，异常就在谁手里决定命运。若项目里有 Flyway / Liquibase、
  `@PostConstruct` 里查库、或 `spring.jpa.properties.jakarta.persistence.validation.mode=callback` 之类
  会在启动期取连接又不吞异常的组件，同一个错就会真的让启动失败。
- 因此本模块文档里凡说「启动就会报错」的地方，准确含义都是「**首次取连接时一定报错**」；
  §10.1、§15.5、§17.1、§17.2、§7.3 的异常文案都是这么验证到的。
- ⚠️ 反过来不成立：**「数据源自检 : 通过」不代表规则完全合法**。自检只执行 `SELECT 1`，
  不引用任何表，所以缺 `!SINGLE` 导致的表元数据缺失（§15.5）照样能通过自检，
  错误要等到第一条真正碰表的 SQL 才出现。自检能兜住的是「规则解析/校验/建池」这一层。
- YAML 本身的语法错误（缩进、`//` 注释）属于另一类：解析失败发生在读文件阶段，消息里没有
  `Failed to initialize pool`，用 `bash scripts/check-yaml.sh` 可以在启动前就抓出来。


---

## 4. 核心术语与本模块的拓扑矩阵

| 术语 | 英文 | 含义 | 本模块例子 |
|---|---|---|---|
| 逻辑表 | logic table | 应用 SQL 里写的表名 | `t_travel_order` |
| 真实表 | actual table | 物理库里真实存在的表 | `sharding_ds_0.t_travel_order_1` |
| 数据节点 | data node | 「库 + 表」的最小路由单位 | `ds_0.t_travel_order_1` |
| 分片节点 | shard node | 一个分片库实例 | `ds_0` |
| 分片键 | sharding column | 用于计算落点的列 | 分库 `user_id`，分表 `id` |
| 复合分片键 | complex sharding column | 多列共同决定落点 | 本模块未用（见 ComplexKeysShardingAlgorithm） |
| 绑定表 | binding tables | 分片规则一致、JOIN 时路由对齐的多张表 | `t_travel_order` + `t_travel_order_item` |
| 广播表 | broadcast table | 每个分片存一份全量数据 | `t_travel` |
| 异构表 | — | 同一逻辑表在各分片结构不同（**分片场景要避免**） | 未使用 |
| 衍生列 | derived column | 加密规则自动使用的密文/摘要列 | `phone_cipher`、`phone_assisted` |

场景一的完整拓扑（2 库 × 2 表 = 4 个数据节点）：

| | `t_travel_order_0` | `t_travel_order_1` | `t_travel`（广播） | `t_travel_route_log_0` | `t_travel_route_log_1` |
|---|---|---|---|---|---|
| **ds_0**（库 `sharding_ds_0`） | ✅ | ✅ | ✅ | ✅ | ✅ |
| **ds_1**（库 `sharding_ds_1`） | ✅ | ✅ | ✅ | ✅ | ✅ |

分片键组合决定唯一落点，本模块的取余算法分片数都是 2（算法本身见 §7.3——注意它**不是**内置 `MOD`）：

```
落库 = ds_{user_id mod 2}
落表 = t_travel_order_{id mod 2}

user_id=1001, id=2001  →  ds_1.t_travel_order_1
user_id=1002, id=2002  →  ds_0.t_travel_order_0
```

> 注意 `id` 是主键兼分表键，而 `id` 又由 ShardingSphere 在 INSERT 时生成——
> 这形成一个「先有 ID 才知道落哪张表」的依赖，正是第 13 节要讲清楚的设计要点。

---

## 5. 分片算法体系

分片算法是「给定分片键值，返回目标节点名」的策略函数。5.5.3 的 SPI 接口是
`org.apache.shardingsphere.sharding.spi.ShardingAlgorithm`，下面派生四类：

| 接口 | 触发条件 | 方法签名要点 | 典型用法 |
|---|---|---|---|
| `StandardShardingAlgorithm<T>` | **单**分片键 | `String doSharding(targets, PreciseShardingValue)` 处理等值；<br>`Collection<String> doSharding(targets, RangeShardingValue)` 处理范围 | 绝大多数场景 |
| `ComplexKeysShardingAlgorithm<T>` | **多**分片键 | `Map<String,Collection<String>> doSharding(targets, ComplexKeysShardingValue)` | `order_time` + `user_id` 共同决定分表 |
| `HintShardingAlgorithm<T>` | 分片值**不在 SQL 里** | `Collection<String> doSharding(targets, HintShardingValue)` | 机房就近、无分片键历史表 |
| `ShardingAutoTableAlgorithm` | **标记接口**，不单独使用 | 额外要求 `int getAutoTablesAmount()` | 由算法自己算出物理表数量，只能在 `autoTables:` 段用，见 §7.3 |
| （无独立接口）Range 增强 | `StandardShardingAlgorithm` 的 range 分支 | 可以只返回区间命中的节点 | 时间冷热分层 |

四个必须知道的细节：

1. **`StandardShardingAlgorithm` 有两个 `doSharding` 重载**。等值走 precise，`BETWEEN / > / <` 走 range。
   自己实现时 range 分支常被忽略——如果偷懒 `return availableTargetNames`，功能正确但等于放弃范围裁剪。
2. **泛型上界是 `Comparable<?>`**，框架不做类型转换。Hibernate 传下来的可能是
   `LocalDate`、`java.sql.Date`、`java.sql.Timestamp`、`java.util.Date` 或字符串，
   实现里必须自己收敛（见 `CommentMonthTableShardingAlgorithm#toLocalDate`）。
3. **返回的是「真实表名 / 数据源名」，不是下标**。框架不会帮你拼前缀，
   要么返回完整名（`t_travel_order_1`），要么保证候选集合里能找到匹配项。
4. **算法能不能配在 `tables:` 段，取决于它有没有多实现一个接口**。
   `ShardingAutoTableAlgorithm` 是「自动分表算法」标记，带它的算法只能配 `autoTables:`——
   这一条卡住了无数照抄官方示例的人，详见 §7.3。

生命周期：`TypedSPI.init(Properties)` 是**默认方法**，规则加载时框架回调它解析 props；
`getType()` 的返回值就是 YAML 里 `type:` 写的字符串，**大小写敏感**。

**本模块对应位置**：`algorithm/` 目录下四个实现类 + `src/main/resources/META-INF/services/org.apache.shardingsphere.sharding.spi.ShardingAlgorithm`。

---

## 6. 行内表达式（Groovy）语法详解

行内表达式（inline expression）是分片配置里最省事的写法，本质是一段 **Groovy 模板**，
由 `InlineShardingAlgorithm` / `HintInlineShardingAlgorithm` / `ComplexInlineShardingAlgorithm` 解析。

> ⚠️ 本项目的 `AGENTS.md` 约定**配置文件里不得出现 `${...}`**。
> 行内表达式的 `${}` 属于 ShardingSphere 语法而非 Spring 占位符，但为了避免误读和扫描告警，
> 本模块的所有 YAML 都用「逐个枚举 actualDataNodes」的写法。语法本身放在这里讲解，
> 你在网上看到的教程和官方示例几乎都用它。

### 6.1 基本语法

```
t_order_${0..15}                      → t_order_0 ... t_order_15        区间
ds_${['db0','db1']}                   → 列表枚举
t_order_${user_id % 4}                → 按列取模（列名会作为 Groovy 变量注入）
t_order_${user_id % 4 + 1}            → 表达式可以有算术
ds_${user_id % 2}.t_order_${id % 4}   → 库表同时带表达式（写在 actualDataNodes 里）
t_order_${0..1, 4..6}                 → 多区间
t_order_${0..15.map{ "t_order_" + it }}  → 复杂 Groovy
```

### 6.2 `actualDataNodes` 的两种等价写法

```yaml
# 写法 A：行内表达式（官方文档常见）
t_travel_order:
  actualDataNodes: ds_${0..1}.t_travel_order_${0..1}

# 写法 B：逐个枚举（本模块采用，效果完全一致）
t_travel_order:
  actualDataNodes: ds_0.t_travel_order_0,ds_0.t_travel_order_1,ds_1.t_travel_order_0,ds_1.t_travel_order_1
```

### 6.3 取值语义与两个坑

- 表达式里出现的列名必须与 `shardingColumn` 一致，否则抛
  `MismatchedInlineShardingAlgorithmExpressionAndColumnException`。
- **INLINE 算法默认拒绝范围查询**：源码里 `doSharding(range)` 直接
  `checkState(allowRangeQuery, ...)`，未开启时抛 `UnsupportedSQLOperationException`，
  文案是 “Since the property of `allow-range-query-with-inline-sharding` is false, inline sharding algorithm can not tackle with range query”。
  开启 `allow-range-query-with-inline-sharding: true` 后它返回**全部候选节点**——也就是不裁剪，
  只是不报错而已。
- `HINT_INLINE` 的默认表达式是 `${value}`（prop 名固定为 `value`），
  **不写 `algorithm-expression` 时，Hint 传什么就路由到什么名字**。
  本模块 `database_hint_inline` 正是利用这一点：代码里 `addDatabaseShardingValue("t_travel_route_log", "ds_1")`
  传的就是数据源名本身，从而既演示了 Hint 分库，又不需要在 YAML 里写 `ds_${0..1}`。
  若写成 `algorithm-expression: ds_${value}`，则 Hint 应传下标 `1`。
- `HintInlineShardingAlgorithm.doSharding` 在 Hint 值为空集合时 `return availableTargetNames`，
  即「没设 Hint 就全路由」，排查「为什么 Hint 表被查了 4 个节点」时先想到这条。

---

## 7. 内置算法清单与 props

以下是 `shardingsphere-sharding-core:5.5.3` 中通过 SPI 注册的**全部**内置分片算法
（`META-INF/services/org.apache.shardingsphere.sharding.spi.ShardingAlgorithm`）：

| type | 实现类 | 实现的接口 | 可用于 | 关键 props | 语义 |
|---|---|---|---|---|---|
| `MOD` | ModShardingAlgorithm | Standard + **Auto** | 仅 `autoTables` | `sharding-count`（必填）、`start-offset`、`stop-offset`、`zero-padding` | 取余，见 §7.1 |
| `HASH_MOD` | HashModShardingAlgorithm | Standard + **Auto** | 仅 `autoTables` | `sharding-count` | 先 hash 再取余，适合非数值分片键 |
| `INLINE` | InlineShardingAlgorithm | Standard | `tables` | `algorithm-expression`（必填）、`allow-range-query-with-inline-sharding` | Groovy 表达式 |
| `COMPLEX_INLINE` | ComplexInlineShardingAlgorithm | Complex | `tables` | `algorithm-expression`、`sharding-columns`、`allow-range-query-with-inline-sharding` | 多列表达式 |
| `HINT_INLINE` | HintInlineShardingAlgorithm | Hint | `tables` | `algorithm-expression`（默认 `${value}`） | Hint 值即目标名 |
| `INTERVAL` | IntervalShardingAlgorithm | Standard | `tables` | `datetime-pattern`、`datetime-lower`、`datetime-upper`、`sharding-suffix-pattern`、`datetime-interval-unit`、`datetime-interval-amount` | 时间区间裁剪（需明确上下界） |
| `AUTO_INTERVAL` | AutoIntervalShardingAlgorithm | Standard + **Auto** | 仅 `autoTables` | `datetime-lower`、`datetime-upper`、`sharding-seconds` | 按固定秒数步进，自动推导表后缀 |
| `VOLUME_RANGE` | VolumeBasedRangeShardingAlgorithm | Standard + **Auto** | 仅 `autoTables` | `range-lower`、`range-upper`、`sharding-volume` | 按「值域宽度」切分，适合连续 ID |
| `BOUNDARY_RANGE` | BoundaryBasedRangeShardingAlgorithm | Standard + **Auto** | 仅 `autoTables` | `sharding-ranges`（如 `1000,2000,3000`） | 按自定义边界切分，适合离散分布 |
| `CLASS_BASED` | ClassBasedShardingAlgorithm | Standard + Complex + Hint | `tables` | `strategy`（STANDARD/COMPLEX/HINT）、`algorithmClassName` | 按类名反射装配算法，**不需要 SPI 注册文件** |

「实现的接口」一列直接决定这张表能不能配在 `tables:` 段——判定逻辑见 §7.3。
注意没有名为 `HINT` 的类型——`HintShardingAlgorithm` 是接口名，内置实现只有 `HINT_INLINE`。

### 7.1 MOD 的取模语义（一个容易写错的细节）

`ModShardingAlgorithm.doSharding` 的真实实现：

```java
String suffix = cutShardingValue(shardingValue.getValue())
        .mod(new BigInteger(String.valueOf(shardingCount)))   // BigInteger.mod
        .toString();
```

`BigInteger.mod()` 按**数学取模**定义，结果恒为非负；这和 Java 的 `%`（余数符号跟随被除数）不同。

| 分片键值 | sharding-count | `BigInteger.mod`（内置 MOD） | `Math.abs(v % c)` | `v % c`（裸取余） |
|---|---|---|---|---|
| 7 | 2 | 1 | 1 | 1 |
| -4 | 2 | 0 | 0 | **-0→0** |
| -4 | 3 | **2** | **1** | **-1** |

结论：
- `sharding-count = 2`（2 的幂的除数里最简单的情形）时，`Math.abs(v % c)` 与内置 MOD **结果一致**；
- `count ≥ 3` 且分片键可能为负时，两种算法**会把同一条数据路由到不同分片**；
- 用裸 `%` 则可能直接得到负数下标，找不到目标表。

所以「自己实现取余分片」时不要照抄 `%` 就完事。本模块的
`UserIdAbsModDatabaseShardingAlgorithm` 故意保留 `Math.abs` 语义并在 Javadoc 与
`custom-sharding-rule.yaml` 注释里写出差异，就是为了让这个坑肉眼可见（配 DEMO 负数用户 ID 验证）。

另外 MOD 的 `start-offset` / `stop-offset` 是**字符串截断**：
`substring(startOffset, length - stopOffset)` 后再取余，
用于「订单号前 4 位是日期、只有后 6 位有意义」这类场景；截断后为空会抛 `ShardingValueOffsetException`。
范围查询时 MOD 的逻辑是：区间无界或跨度 ≥ `shardingCount - 1` → 返回全部节点；否则**逐个整数枚举取余**做精确裁剪。

### 7.2 autoTables：让算法自己算出表数量

`tables:` 与 `autoTables:` 是 `!SHARDING` 规则下并列的两段，前者要写 `actualDataNodes`，后者只写 `actualDataSources`：

```yaml
- !SHARDING
  autoTables:
    t_order_archive:
      actualDataSources: ds_0            # 逗号分隔；留空则取规则里的全部数据源
      shardingStrategy:
        standard:
          shardingColumn: order_id
          shardingAlgorithmName: auto_mod   # 必须是「自动分表算法」
  shardingAlgorithms:
    auto_mod:
      type: AUTO_INTERVAL
      props:
        datetime-lower: "2025-01-01 00:00:00"
        datetime-upper: "2025-04-01 00:00:00"
        sharding-seconds: 2592000           # 每月一张 → 算法推算出 3 张表
```

它的价值是**免去手写（或用行内表达式拼）一长串表名**：框架调用
`ShardingAutoTableAlgorithm.getAutoTablesAmount()` 拿到表数量，再由
`DataNodeUtils.getFormattedDataNodes(amount, logicTable, dataSources)` 生成节点集合
（`ShardingTable` 的 `getDataNodes`，5.5.3 源码）。分表后缀固定为 `{逻辑表}_{序号}`，序号从 0 开始。

### 7.3 硬约束：tables 段不能用自动分表算法（本模块踩过的坑）

5.5.3 的 `ShardingRule` 在装配规则时会做两个方向相反的校验：

```java
// ShardingRule.checkManualShardingAlgorithm —— tables: 段
ShardingSpherePreconditions.checkState(!(shardingAlgorithm instanceof ShardingAutoTableAlgorithm),
        () -> new AlgorithmInitializationException(shardingAlgorithm,
                "`%s` tables sharding configuration can not use auto sharding algorithm.", logicTable));

// ShardingRule.checkAutoShardingAlgorithm —— autoTables: 段
ShardingSpherePreconditions.checkState(shardingAlgorithm instanceof ShardingAutoTableAlgorithm, ...);
```

于是判定规则非常干脆：**看算法类有没有实现 `ShardingAutoTableAlgorithm` 接口**。
内置算法里 MOD、HASH_MOD、AUTO_INTERVAL、VOLUME_RANGE、BOUNDARY_RANGE 都实现了它
（前两个是为了 `getAutoTablesAmount() = sharding-count`，后三个是 `= 区间个数`），
所以它们**只能**配在 `autoTables:`；INLINE、COMPLEX_INLINE、INTERVAL、CLASS_BASED、HINT_INLINE 没实现，
**只能**配在 `tables:`（`autoTables` 段反过来要求算法必须是「自动分表算法」，两类配置不能互换）。

照抄官方「分片算法」页的示例把 `type: MOD` 写进手工 `tables:` 规则，第一次连库就会报
（本模块实测；应用不会启动失败，症状见 §3.1）：

```
Algorithm 'ModShardingAlgorithm' initialization failed, reason is:
`t_travel_order` tables sharding configuration can not use auto sharding algorithm.
```

**那场景一为什么不直接改用 autoTables？** 因为 `ShardingTable` 处理 `autoTables` 的构造器里写着：

```java
databaseShardingStrategyConfig = new NoneShardingStrategyConfiguration();  // 分库策略被写死为「不分库」
tableShardingStrategyConfig = tableRuleConfig.getShardingStrategy();
```

而 `NoneShardingStrategy.doSharding()` 的实现是 `return availableTargetNames;`——**返回全部数据源**。
也就是说 `autoTables` 是「分表不分库」：如果 `actualDataSources` 填两个库，同一条 INSERT 会往两个库各写一份。
本模块场景一要演示的是「`user_id` 分库 + `id` 分表」的双维度路由，autoTables 表达不了，
只能保留手工 `actualDataNodes` + 非自动算法。于是场景一的算法配置是：

| 规则名 | type | 注册方式 | 说明 |
|---|---|---|---|
| `database_abs_mod` | `ABS_MOD` | SPI（`META-INF/services`） | 自定义绝对值取余，同时实现 precise 与 range |
| `order_abs_mod` | `CLASS_BASED` | 内置包装器，`algorithmClassName` 指向同一个类 | 演示「不想写 SPI 文件」时的另一种装配方式 |
| `order_item_abs_mod` | `ABS_MOD` | SPI | 与主表同构，保证绑定表成立 |
| `database_hint_inline` | `HINT_INLINE` | 内置 | Hint 分库，默认表达式「Hint 值即目标名」 |
| `route_log_table_hint` | `TABLE_INDEX_FROM_HINT` | SPI | Hint 分表，见 `RouteLogTableHintShardingAlgorithm` |

> 想要体验内置 MOD，可以把 `t_travel_order` 整段搬到 `autoTables` 并把 `actualDataSources` 缩成一个库，
> 但那样就没有分库路由可看了——这正是「功能越省事，可表达的路由形态越少」的一个典型例子。

**本模块对应位置**：场景一使用 `ABS_MOD` / `CLASS_BASED` / `HINT_INLINE`（见上表），
场景二使用两个自定义算法并在注释里与 `INTERVAL`、`CLASS_BASED` 做对比。

---

## 8. 自定义分片算法：三步接入 + 本模块四个实现

### 8.1 三步接入

```
① 实现接口            implements StandardShardingAlgorithm<Comparable<?>>（或 Hint / ComplexKeys）
                      必须实现 getType()，返回值即 YAML 里的 type
② SPI 注册            在 src/main/resources/META-INF/services/
                      org.apache.shardingsphere.sharding.spi.ShardingAlgorithm 里写实现类全名（一行一个）
③ YAML 引用           shardingAlgorithms:
                        my_algo:
                          type: MY_ALGO        # 与 getType() 完全一致，大小写敏感
                          props: { ... }       # 由 init(Properties) 读取
```

漏掉第 ② 步的报错通常是 `Cannot load SPI implementation: MY_ALGO`；
写错大小写同样是这个报错，**不会**提示「找到但大小写不符」，排查时容易绕路。

不想写 SPI 文件时，用内置的 `CLASS_BASED` 包装器按类名装配（本模块 `order_abs_mod` 就是这么配的）：

```yaml
shardingAlgorithms:
  order_abs_mod:
    type: CLASS_BASED
    props:
      strategy: STANDARD                                   # 必须与规则里用到的策略类型一致
      algorithmClassName: com.example.sharding.algorithm.AbsModShardingAlgorithm
      sharding-count: 2                                    # 其余 props 原样透传给算法的 init()
```

`ClassBasedShardingAlgorithmFactory` 走 `Class.forName(...)` + 无参构造 + `init(props)`，
依次尝试线程上下文类加载器、框架自身类加载器、系统类加载器——
所以算法类**必须留在主 classpath 上**（Spring Boot fat jar 的 `BOOT-INF/classes` 满足条件），
且**必须保留公有无参构造函数**，否则报 `ShardingAlgorithmClassImplementationException` 或反射异常。
两种方式的取舍：SPI 注册后 type 名字随 jar 分发给别人复用；CLASS_BASED 更轻，适合只在当前工程用的算法。

### 8.2 本模块的四个实现

| 类 | type | 接口 | 教什么 |
|---|---|---|---|
| `AbsModShardingAlgorithm` | `ABS_MOD` | Standard | 取代内置 MOD 的可复用取余算法（原因见 §7.3）；目标名「后缀数字优先、字典序兜底」两级匹配 |
| `UserIdAbsModDatabaseShardingAlgorithm` | `USER_ID_ABS_MOD_DB` | Standard | 最小可用的自定义分库算法：props 解析、`Math.abs` 语义、候选集排序、非数值入参兜底 |
| `CommentMonthTableShardingAlgorithm` | `COMMENT_MONTH_TABLE` | Standard | 日期分表：precise 走精确月表（找不到目标表时给出可行动异常而非 NPE），range 逐月裁剪，多类型入参收敛 |
| `RouteLogTableHintShardingAlgorithm` | `TABLE_INDEX_FROM_HINT` | Hint | Hint 分表：把 Hint 值（下标或全名）映射到真实表名，映射不到时退回全路由 |

### 8.3 自定义算法的三条设计原则

1. **可复现**：同一个分片键值任何时候都必须返回同一个节点，否则数据「写进去查不出来」。
2. **不抛异常于「无解」**：range 分支拿不到有效边界时，宁可返回全部候选（查得慢但结果对），
   也不要返回空集合（结果为空是数据丢失级别的故障）。本模块的
   `CommentMonthTableShardingAlgorithm` 就遵循这一点：越界月份回退全表扫描。
3. **精确路由失败要显式报错**：precise 分支如果目标表不存在，抛带业务语义的异常
   （本模块抛的是「评价日期 xxx 对应的月表 t_travel_comment_yyyyMM 不存在，请先执行建表脚本」），
   比 MySQL 的 `Table doesn't exist` 更早、更准。

---

## 9. 路由：一条 SQL 是怎么被决定打到哪个库哪张表的

内核流程：**解析 → 路由 → 改写 → 执行 → 归并**。路由阶段的分支逻辑在
`ShardingStandardRouteEngine#getDataNodes`（5.5.3）里，读一遍这段源码，分片模型就通了：

```java
if (isRoutingByHint(shardingRule, shardingTable)) {        // 库策略和表策略【都】是 hint
    return routeByHint(...);
}
if (isRoutingByShardingConditions(shardingRule, shardingTable)) {  // 两者【都】不是 hint
    return routeByShardingConditions(...);                 // 从 SQL 的 WHERE 提取分片键
}
return routeByMixedConditions(...);                        // 一 hint 一 standard 的混合
```

```java
private boolean isRoutingByHint(...) {
    return databaseShardingStrategyConfiguration instanceof HintShardingStrategyConfiguration
        && tableShardingStrategyConfiguration    instanceof HintShardingStrategyConfiguration;
}
```

由此得到三个**必须记住**的结论：

1. **`isRoutingByHint` 要求「分库策略 + 分表策略」同时是 hint**。
   若只把分库配成 hint、分表仍是 standard（MOD），会落到 `routeByMixedConditions`：
   那一层用 Hint，另一层从 SQL 条件取值——表现上「Hint 只对一半生效」。
   本模块为了演示干净的 Hint 路由，专门建了 `t_travel_route_log` 表，库表策略**都**配成 hint。
   这是最容易在网上教程里被略过、实际配置时最容易误解的一点。
2. **standard（如 MOD）策略根本不看 HintManager**。
   源码里取分片值的方法是 `getDatabaseShardingValues(...)`，只有当
   `isGettingShardingValuesFromHint(strategy)`（即 strategy instanceof HintShardingStrategy）时才从 Hint 取，
   否则从 `ShardingConditions`（SQL 的 WHERE）取。
   所以「给 `t_travel_order` 设了 HintManager 却仍按 user_id 路由」不是 bug，是设计。
3. **SQL 注释 Hint 优先于 HintManager**。`getDatabaseShardingValuesFromHint()` 先判断
   `isRoutingBySQLHint()`，命中就用注释里的值。调试时用注释 Hint、上线时用 HintManager，两者互不干扰。

### 9.1 三种路由形态与代价

以场景一（2 库 2 表，共 4 节点）为例：

| WHERE 条件 | 分库结果 | 分表结果 | 命中节点数 | `Actual SQL` 日志行数 | 形态 |
|---|---|---|---|---|---|
| `user_id = ? AND id = ?` | 1 库 | 1 表 | **1** | **1** | 精准路由（目标） |
| `user_id = ?` | 1 库 | 2 表 | 2 | **1** | 半精准，同库两表被拼成一条 UNION ALL |
| `id = ?` | 2 库 | 1 表 | 2 | 2 | 半精准，跨库无法合并 |
| `travel_date BETWEEN ? AND ?` | 2 库 | 2 表 | 4 | 2 | 全路由（要避免） |
| `order_status = 'PAID'` | 2 库 | 2 表 | 4 | 2 | 全路由；配了审计的表还会被拦，见 §11 |
| `user_id = ? ORDER BY created_time DESC LIMIT 0,10` | 1 库 | 2 表 | 2 | **2** | 有 ORDER BY/分页 → 合并被禁用 |

「命中节点数」是真实执行的物理分片数，「日志行数」是 `sql-show` 打出的 `Actual SQL` 行数——
**两者通常不相等**，原因见 §9.3。

**优化方向永远是「让 SQL 带上分库键，再带上分表键」**。
分片键选择的第一原则不是「数据分布均匀」，而是「**出现在绝大多数查询的 WHERE 里**」。

### 9.2 怎么读 SQL 日志

开启 `props.sql-show: true` 后，日志按顺序输出（logger 名 `org.apache.shardingsphere.sql`，
来自 `SQLLogger` 的 `@Slf4j(topic = ...)`；**老资料里的 `ShardingSphere-SQL` 在 5.5.x 已不存在**，
用它配 `logging.level` 不会报错，但也不会生效——这是个静默陷阱）：

```
Logic SQL: SELECT id,user_id,... FROM t_travel_order WHERE user_id=? AND id=?
Actual SQL: ds_1 ::: SELECT ... FROM t_travel_order_1 WHERE user_id=? AND id=? ::: [1]
```

源码位置：`shardingsphere-infra-executor:5.5.3` 的
`org.apache.shardingsphere.infra.executor.sql.log.SQLLogger`。三种输出形态：

| 形态 | 何时出现 | 文案 |
|---|---|---|
| Logic SQL | `sql-show=true` 时恒定第一条 | `Logic SQL: {逻辑 SQL}` |
| Actual SQL（普通） | 默认（`sql-simple: false`） | `Actual SQL: {数据源名} ::: {改写后 SQL} ::: {参数列表}`（无参数时省略第三段） |
| Actual SQL（简版） | `props.sql-simple: true` | `Actual SQL(simple): {数据源名集合} ::: {执行单元数量}` |

- `Logic SQL`：应用/JPA 真正发出的语句（表名是逻辑表）。
- `Actual SQL`：**改写并路由后**下发到具体数据源的语句，一行 = 一个 `ExecutionUnit` = 一次真实 JDBC 执行。
  「出现几行」只代表**下发次数**，不代表命中了几个物理分片；同库多表会被合并进一行，见 §9.3。
- 想快速看「打到哪些库 + 一共下发几条」时，`sql-simple: true` 更清爽；它打印的数量同样是**合并后**的执行单元数。
- 观察方法：同一接口换不同入参调用，数 `Actual SQL` 的行数并看语句里出现了几张物理表。
  本模块几乎所有接口都提供了这个观察点，部分接口还在出参里给了 `routeHint` 字段
  （用同样的算法在 Java 侧复算一遍落点，方便对照）。

### 9.3 节点数 ≠ 日志行数：同库 UNION ALL 合并

这是「数 SQL 条数」这种学习法最大的坑，根因在
`shardingsphere-infra-rewrite-core:5.5.3` 的 `RouteSQLRewriteEngine#rewrite`：

```java
// 1) 先按「实际数据源名」把路由单元分组
aggregateRouteUnitGroups(routeContext.getRouteUnits())
// 2) 组内满足条件时，整组合并成一个 SQL 单元
String.join(" UNION ALL ", sql)      // createSQLRewriteUnit(...)
// 3) 参数列表也是各分片首尾相接 → 同一条 UNION ALL 里 user_id=1 会出现 N 次
params.addAll(getParameters(...))
```

也就是说：**同一个数据源里的多张分片表，会被拼成一条 `SELECT ... UNION ALL SELECT ...` 一次性下发**。
跨库则永远不可能合并（不同 JDBC 连接）。于是 `user_id=?` 这种「1 库 2 表」的查询，
命中 2 个节点却只有 1 行日志，语句里能看到 `t_travel_order_0` 和 `t_travel_order_1` 两个表名。

第 3 步的「参数首尾相接」是可直接对照日志验证的：`GET /api/order/status/PAID` 命中 4 节点，
日志只有 2 行，而每行的参数尾巴是 **`::: [PAID, PAID]`** —— 一个占位符对应两个值，
因为两个分片各自的 `WHERE order_status=?` 都带一份同样的参数：

```
Actual SQL: ds_0 ::: … from t_travel_order_0 to1_0 where to1_0.order_status=?
                    UNION ALL … from t_travel_order_1 to1_0 where to1_0.order_status=? ::: [PAID, PAID]
Actual SQL: ds_1 ::: …（同上）                                                          ::: [PAID, PAID]
```

参数重复不是 bug，但它解释了为什么合并后的语句不能再用「占位符个数 == 参数个数」做校验，
也提醒一件事：**看 `Actual SQL` 里的参数列时，先数语句里 `?` 的个数**，否则会误以为多传了参数。

`isNeedAggregateRewrite` 的判定逐条对应下面的「不合并」条件（任一命中就按节点逐条下发）：

| 条件 | 源码判据 | 影响 |
|---|---|---|
| 不是 SELECT | `!(sqlStatementContext instanceof SelectStatementContext)` | INSERT/UPDATE/DELETE 每个节点一条，行数 == 节点数 |
| 该库只路由到 1 个分片 | `1 == routeUnits.size()` | 精准路由天然 1 行 |
| 关闭合并开关 | `1 == maxUnionSizePerDataSource` | 见下文调参 |
| 投影含 DISTINCT | `getProjectionsContext().isDistinctRow()` | 去重语义要留给归并引擎 |
| 含子查询或 JOIN | `isContainsSubquery() \|\| isContainsJoinQuery()` | 绑定表 JOIN 因此仍是「每分片一条」 |
| 含 ORDER BY 或分页 | `!getOrderByContext().getItems().isEmpty() \|\| getPaginationContext().isHasPagination()` | 排序要跨片归并，不能先拼 UNION ALL |
| 含锁子句 | `getSqlStatement().getLock().isPresent()` | `FOR UPDATE` 每片独立加锁 |

全不命中时才会合并，且 `routeUnits.size() <= maxUnionSizePerDataSource` 时**整组只产出 1 个单元**；
超过上限则按 `max-union-size-per-datasource` 分批（例如每库 4 张表、上限设 3 → 每库 2 行日志）。

两个可调属性（`ConfigurationPropertyKey`，5.5.3 默认值）：

```yaml
props:
  sql-show: true
  # sql-simple: true                      # 只打「数据源集合 + 单元数」，日志量大时用
  # max-union-size-per-datasource: 1      # Integer.MAX_VALUE 的默认值改成 1 → 彻底禁用同库合并
```

**把日志行数调成与节点数一致**是做对照实验的实用技巧：临时加
`max-union-size-per-datasource: 1`，每行日志就恰好对应一个物理分片，数行数即可验证路由；
但生产上不建议这么设——合并成一条 UNION ALL 少一次网络往返与连接占用。

**本模块对应位置**：`TravelOrderDao` 每个方法的注释写明了「命中节点数 / 预期日志行数」两栏；
`TravelOrderController` 的 `/detail`、`/user/{id}`、`/status/{s}`、`/range`、`/page` 构成一组对照实验；
`GET /sharding/api/comment/*`（场景二）演示「同库 3 张月表合并成 1 行」。

**还有一种极端情况：0 行。** `Logic SQL` 与 `Actual SQL` 是**同一处、成对打印**的——
`org.apache.shardingsphere.infra.connection.kernel.KernelProcessor#generateExecutionContext` 的顺序是
`check → route → rewrite → createExecutionContext → logSQL`，日志是最后一步。
所以只要 SQL 在解析、绑定、合法性检查、路由、改写任一环节抛异常，**日志里连 `Logic SQL` 都不会出现**。
本模块有三处正是这样（都已实测）：§11 的分片审计拦截、§15.5 缺 `!SINGLE` 的表元数据缺失、
§16.3 加密列上的 `LIKE`。反过来，「日志里没有这条 SQL」并不等于「请求没到数据库」，
先去看异常，别在 SQL 日志里空找。

**实测对照（本模块 2 库 × 2 表，2026-12-08 以 `dev,sharding` 启动后逐个调用统计 `Actual SQL` 行数得出）**

| 接口 | 节点数 | 日志行数 | 说明 |
|---|---|---|---|
| `GET /api/order/detail?userId=1&orderId=…` | 1 | 1 | 精准 |
| `GET /api/order/user/1` | 2 | 1 | 同库两表 UNION ALL |
| `GET /api/order/status/PAID` | 4 | 2 | 每库一条 UNION ALL，参数为 `[PAID, PAID]` |
| `GET /api/order/range?begin=…&end=…` | 4 | 2 | 非分片键全路由，同库仍合并 |
| `GET /api/order/statistics?userId=1` | 2 | 2 | COUNT 与 SUM 两条逻辑 SQL，各合并成 1 行 |
| `POST /api/order/page`（带 userId，页取满） | 2 | 2 + 1 | 分页禁合并；另有 1 行 COUNT（§12） |
| `GET /api/order/group`（GROUP BY + ORDER BY） | 4 | 4 | ORDER BY 禁合并 |
| `GET /api/order/join/items` | 2 | 2 | JOIN 禁合并 |
| `GET /api/order/join/travel`（分片表 × 广播表） | 2 | 2 | JOIN 禁合并，广播表在本库直接 JOIN |
| `GET /api/travel/list`（广播表） | 1 个库 | 1 | 读只走一个库，多次调用会在 ds_0/ds_1 间轮转 |
| `POST /api/travel/save`（广播表） | 2 | 2 | 写才广播到全部库 |

**场景二（`dev,custom`，2 库 × 3 月表）的同一组实测**（2026-12-08，统计口径同上，只数 `org.apache.shardingsphere.sql` 打出的行）

| 接口 | 命中节点 | `Logic` / `Actual` 行数 | 说明 |
|---|---|---|---|
| `GET /api/comment/preview?userId=1&date=2025-11-05` | —— | 0 / 0 | 纯应用侧复算落点，**根本不经过驱动**，所以没有任何 SQL 日志 |
| `GET /api/comment/precise?userId=1&date=2025-11-05` | 1 | 1 / 1 | 库键 + 表键齐全 → `ds_1 ::: … t_travel_comment_202511 …` |
| `GET /api/comment/range?userId=1&begin=2025-11-01&end=2025-12-31` | 2 | 1 / 1 | 逐月裁剪只留 202511、202512，同库合并成 1 条 UNION ALL |
| `GET /api/comment/user/1`（只有库键） | 3 | 1 / 1 | **同库 3 张月表合并成 1 行**（本节开头那条结论的出处） |
| `GET /api/comment/travel/1`（无库无表键） | 6 | 1 / 2 | 2 库 × 3 表全路由，每库一条 UNION ALL |
| `GET /api/comment/avg-score?userId=101&begin=2025-10-01&end=2025-12-31` | 3 | 1 / 1 | 聚合同样被合并；改写时补了 `COUNT(score) AS AVG_DERIVED_COUNT_0, SUM(score) AS AVG_DERIVED_SUM_0`，归并层按「分片 count + sum」还原加权平均——故意造 4 行（10 月 score=5，11 月三行 score=1）实测返回 **2.0**，而不是各片均值的算术平均 3.0 |
| `POST /api/comment/create` | 1 | 1 / 1 | `insert into t_travel_comment_202511 …`，逻辑表名已被替换成物理月表 |

计数口径提醒：`TravelCommentServiceImpl` / `TravelOrderServiceImpl` 自己的中文日志里也带
「Logic SQL」「Actual SQL」这些词（例如「按明文手机号等值查询返回 N 行；Logic SQL 是…」），
`grep -c "Actual SQL"` 会把它们一起算进去。要数准日志行数，先按 logger 名过滤：
`grep "org.apache.shardingsphere.sql" app.log | grep -c "Actual SQL:"`。


---

## 10. 绑定表与广播表

### 10.1 绑定表：消除 JOIN 的笛卡尔积路由

`t_travel_order`（分库 user_id / 分表 id）与 `t_travel_order_item`（分库 user_id / 分表 order_id）
分片规则同构，且 `item.order_id == order.id`，因此**同一个订单的主表和明细必然落在同一个数据节点**。

不声明绑定表时，`JOIN` 会被当作两张互不相干的表做**全节点笛卡尔积**路由；
声明后框架按节点一一对齐下推：

```sql
-- 逻辑 SQL
SELECT o.id, i.traveler_name FROM t_travel_order o
  JOIN t_travel_order_item i ON o.id = i.order_id
 WHERE o.user_id = 1001;
```

| 是否绑定 | 2 库 2 表下的 JOIN 次数 |
|---|---|
| 未绑定 | 4 × 4 = **16**（每库内部仍是本地下推，跨节点两两组合） |
| 已绑定 | 2 库 × 2 表 = **4**，且只有分库键命中的那 1 库被执行 → **2** 次 |

绑定条件（三条同时满足）：

1. 两张表使用**相同**的分库键与分库算法、相同的分表键与分表算法（`bindingTables` 列表显式声明）；
2. 关联条件里两张表的分片键值**相等**（`ON o.id = i.order_id`）；
3. 分片数量一致。

**会静默退化的是「忘了声明 `bindingTables`」**——一旦声明，上面三条就不是“建议”，
而是启动期的硬校验：`ShardingRuleChecker.isValidBindingTableConfiguration()`（sharding-core:5.5.3）
在规则加载时逐组比对，任一条不成立都会抛异常（不是“静默退化”）。注意「规则加载」发生在**首次取连接**时，
本模块实测：应用仍然启动成功，只是此后所有接口都是 `code:500`，所以要看「数据源自检」日志而不是看进程存活（§3.1）。
校验点与对应异常：

| 校验点 | 源码方法 | 不通过的异常 |
|---|---|---|
| 逻辑表在 `tables:` 里存在 | `getShardingTable()` | `ShardingTableRuleNotFoundException` |
| 各表实际数据源名**集合相等** | `isValidActualDataSourceName()` | `InvalidBindingTablesException: Invalid binding table configuration.` |
| 每个数据源下**去掉前缀**的表名集合相等 | `isValidActualTableName()` | 同上 |
| 分库、分表两级算法配置一致 | `isBindingShardingAlgorithm()` | 同上 |
| 物理表后缀必须是**数字** | `checkBindingTablesNumericSuffix()` | `InvalidBindingTablesException: Alphabetical table suffixes are not supported in binding tables '%s'.` |

第 4 行的判定顺序值得注意：两张表的算法都是行内表达式时，比较的是**表达式字符串是否相等**；
否则回退到比较 `AlgorithmConfiguration`，而它只含 `type` + `props` 两个字段——
**既不看算法名，也不看行为是否等价**。所以本模块这两处看起来随意的配置其实是被校验逼出来的：

```yaml
tables:
  t_travel_order:      { tableStrategy: { standard: { shardingAlgorithmName: order_abs_mod } } }
  t_travel_order_item: { tableStrategy: { standard: { shardingAlgorithmName: order_abs_mod } } }  # 同一个名字
shardingAlgorithms:
  order_abs_mod:
    type: CLASS_BASED
    props: { strategy: STANDARD, algorithmClassName: com.example.sharding.algorithm.AbsModShardingAlgorithm, sharding-count: 2 }
```

- 主表与明细表**共用** `order_abs_mod`：共用名字是最省事的同构写法，反正 `AlgorithmConfiguration` 相同即可。
- 若把明细表改成 `invoice_abs_mod`（`type: ABS_MOD`，同样按 %2 路由）：语义完全等价，但 `type` 与 `props` 都不同 →
  首次取连接即抛 `InvalidBindingTablesException: Invalid binding table configuration.`。
  **本模块实测过这条改动**：日志出现
  `HHH000342: Could not obtain connection to query metadata` +
  `PoolInitializationException: Failed to initialize pool: Invalid binding table configuration.`，
  然后应用照常 `Started ShardingApplication`，接口全部返回 `code:500`（详见 §3.1）。
- 若只把 `sharding-count` 从 2 改成 4：`props` 不等 → 同样被拒。这正是想要的效果——
  路由歧义在第一次连库时就暴露，而不是留在生产环境的错误结果里。
- `t_travel_invoice` 与订单表分片方式一致却**故意不进** `bindingTables`，就是为了用另一个算法名 `invoice_abs_mod`；
  一旦加进去，同构校验立刻会拒掉这套配置。

同理，`isValidActualTableName()` 比对的是剥掉 `actualDataNodes` 前缀后的表名集合，
所以 `t_travel_order_0/1` 与 `t_travel_order_item_0/1` 的后缀集合 `{0,1}` 相等才通过；
若明细表按字母后缀建表（`t_travel_order_item_a`），会先被 `checkBindingTablesNumericSuffix()` 挡下——
字母后缀无法参与取模对齐，绑定关系没有意义。

### 10.2 广播表：小表全量复制

`t_travel` 通过 `!BROADCAST` 规则声明为广播表：

- **写**（INSERT/UPDATE/DELETE/ALTER）会**下发到所有分片**，因此各分片数据一致；
- **读**只走其中一个分片——实测 `GET /api/travel/list` 的日志每轮只有 1 行 `Actual SQL`，
  且数据源在 `ds_0` / `ds_1` 之间**轮转**（由 `ROUND_ROBIN` 负载均衡选，不是固定读 ds_0）。
  `count(*)`、`SUM` 之类的聚合读同样只落一个库，因为各库数据一致，读一遍就够；
- 与分片表 JOIN 时可以**下推到分片本地**执行，避免跨库聚合——这是广播表最大的价值。
  本模块 `GET /api/order/join/travel` 里，`t_travel_order` 的每个分片各自与本地 `t_travel` 关联。

广播表的两个注意点（本模块都做了对应处理）：

1. **主键不能用 AUTO_INCREMENT**。两个库各自自增会得到不同值，导致同一条线路在 ds_0 是 5、在 ds_1 是 6。
   本模块的做法：应用侧用 `com.example.common.utils.Snowflake` 显式赋 ID 再插入（见 `TravelServiceImpl`）。
2. **广播表不参与分片路由**，别把它写进 `actualDataNodes`。

**本模块对应位置**：`sharding-rule.yaml` 的 `bindingTables` / `!BROADCAST` 段，
接口 `GET /sharding/api/order/join/items`、`GET /sharding/api/order/join/travel`。

---

## 11. 分片审计

```yaml
# sharding-rule.yaml —— 本模块把审计挂在发票表上
t_travel_invoice:
  auditStrategy:
    auditorNames:
      - dml_sharding_conditions     # 必须与下方 auditors: 的 key 完全一致（源码用 map.get 取）
    allowHintDisable: true
auditors:
  dml_sharding_conditions:
    type: DML_SHARDING_CONDITIONS   # 5.5.3 唯一的内置审计器
```

内置审计器 `DML_SHARDING_CONDITIONS` 的实现只有十几行
（`sharding-core:5.5.3` 的 `DMLShardingConditionsShardingAuditAlgorithm#check`）：

```java
if (sqlStatementContext.getSqlStatement() instanceof DMLStatement) {                 // ①
    if (tablesContext.getTableNames().stream().anyMatch(rule::isShardingTable)) {    // ②
        checkNotEmpty(new ShardingConditionEngine(...).createShardingConditions(...),
                DMLWithoutShardingKeyException::new);                                 // ③
    }
}
```

三个判定的学习价值都在细节里：

1. **①「DML」包含 SELECT**。`SelectStatement` 是 `DMLStatement` 的子类，
   所以**分片审计同样拦「无分片键的 SELECT」**。网上常见的「审计只管写」是误读。
2. **②只有真正涉及分片表才检查**。语句里的表名只要有一张是分片表就进入检查；
   纯查广播表 / 单表不会触发。
3. **③检查的是「能不能算出分片条件」**，而不是「有没有查到数据」——
   因此空表同样被拦，本模块的 `audit-compare` 接口在无数据时也能复现该异常。

审计发生在 `ShardingSQLAuditor`（`SQLAuditor` SPI），位置在**路由与改写之前**，
所以被拦的语句连 `Logic SQL` 都不会打印；这是「日志里找不到那条 SQL」的常见原因。

异常与含义：

| 报错 | 含义 |
|---|---|
| `DMLWithoutShardingKeyException: Not allow DML operation without sharding conditions.` | 审计直接拒绝（本模块实测文案） |
| `Sharding column 'xxx' cannot be null` | 带了列名但值为 null，分片条件仍算不出来 |
| `Database xxx lacks sharding condition of table t_travel_invoice` | 路由阶段的同类提示（文案随版本变化） |

经 Spring Data JPA 调用时上述异常会被 Hibernate / Spring 层层包装，实测最外层是
`InvalidDataAccessResourceUsageException: JDBC exception executing SQL [<原始 JPQL 生成的 SQL>]
[Not allow DML operation without sharding conditions.] [n/a]; SQL [n/a]`
（链路：`DMLWithoutShardingKeyException` → `java.sql.SQLException` → `SQLGrammarException`
→ `InvalidDataAccessResourceUsageException`）。关键文案在最内层，所以
`TravelInvoiceServiceImpl#describeException` 沿 cause 链把消息串起来返回。

`allowHintDisable: true` 才允许用内联 Hint 临时关闭审计（`ShardingSQLAuditor#audit` 的判定）：

```java
if (!auditStrategy.isAllowHintDisable() || !disableAuditNames.contains(each.toLowerCase())) {
    rule.getAuditors().get(each).check(...);
}
```

- `disableAuditNames` 来自 `HintValueContext`，由 SQL 注释 Hint 注入：

```sql
/* SHARDINGSPHERE_HINT: DISABLE_AUDIT_NAMES=dml_sharding_conditions */ SELECT * FROM t_travel_invoice
```

- **Hint 里的名字必须小写**：比较用 `each.toLowerCase()`，写 `DML_SHARDING_CONDITIONS` 不生效；
  而 `auditorNames` 的配置值又要能被 `getAuditors().get(each)` 命中，必须与 `auditors:` 的 key 严格一致。
  两边都用小写最省心。
- 多个审计器名以空格分隔（内联 Hint 的值按空格切分）。
- 一条 SQL 涉及多张带审计的分片表时，**每个表的审计策略都会跑一遍**，
  漏掉任意一个名字仍然会被拦。

**本模块对应位置**：`sharding-rule.yaml` 的 `t_travel_invoice.auditStrategy` + `auditors:` 段。
`t_travel_order` **故意不配**审计——否则 `/status/{orderStatus}` 这类「全路由读」演示接口会全部报错
（见该文件 55 行附近的行内注释）。
对照实验接口 `GET /sharding/api/invoice/audit-compare`：第一步无分片键查询被拦、第二步加 Hint 放行；
`TravelInvoiceServiceImpl#compareAudit` 刻意**不加** `@Transactional`，
否则第一次失败会把事务标记为 rollback-only，第二次根本执行不到。

---

## 12. 归并：跨分片 ORDER BY / GROUP BY 分页

多个分片各自返回结果后，ShardingSphere 在内存里做归并（`sharding-core-merge`）。四种策略：

| 策略 | 适用 | 说明 |
|---|---|---|
| 归并（Sort Merge） | `ORDER BY` | 各分片已排序，做类似归并排序的多路合并，流式输出 |
| 分组（Group By） | `GROUP BY` + 聚合 | 按分组键聚合各分片的中间结果 |
| 去重（Distinct） | `DISTINCT` | 按去重列值去重 |
| 排序（Order By） | `COUNT/MIN/MAX/SUM/AVG` 无分组 | 直接取各分片结果做最终计算 |

三个高频陷阱：

1. **`SELECT` 列表里没写排序列，归并就拿不到值**。Hibernate 生成的投影列必须包含 ORDER BY 列，
   本模块的分页查询因此显式按 `created_time` 排序且该列在实体投影中。
2. **跨分片深分页是性能悬崖**。`LIMIT 100000, 10` 在 4 个分片上会各取 `100010` 行，
   归并后再丢弃——内存与网络都是线性放大。解法（按有效性排序）：
   ① 让 SQL 带分片键，退化成单分片分页；② 改写为「游标分页」`WHERE id > ? ORDER BY id LIMIT 10`；
   ③ 禁止跳页，只允许「下一页」。本模块 `POST /sharding/api/order/page` 用第 1 页/第 2 页演示，
   出参 `OrderPageVo.routeHint` 标注了日志行数。
   注意分页语句与配套的 COUNT 语句**日志行数不同**：数据查询带 `ORDER BY` + `LIMIT`，
   按 §9.3 的规则不做同库合并（每节点一条）；COUNT 语句两者都没有，同库节点被合并成一条 `UNION ALL`。
   更意外的是：**COUNT 语句不一定存在**。Spring Data 的
   `PageableExecutionUtils.getPage(content, pageable, totalSupplier)`（spring-data-commons:3.5.13，
   注意包名已从 3.4 的 `repository.support` 迁到 `support`）在「本页没取满」时直接用 content 推算 total、
   完全跳过 count 查询——前提假设正如该类 Javadoc：*data queries are cheaper than COUNT queries*。

   ```java
   if (pageable.isUnpaged()) return new PageImpl<>(content, pageable, content.size());
   if (isPartialPage(content, pageable)) {                 // pageSize > content.size()
       if (isFirstPage(pageable)) return new PageImpl<>(content, pageable, content.size());
       else if (!content.isEmpty())
           return new PageImpl<>(content, pageable, pageable.getOffset() + content.size());
   }
   return new PageImpl<>(content, pageable, totalSupplier.getAsLong());   // ← 只有这里才发 COUNT
   ```

   实测（`userId=1` → 命中 ds_1 的 2 张表，该用户在库里共 4 行）：

   | 请求 | 命中页状态 | 数据 SQL 行 | COUNT SQL 行 | total 来源 |
   |---|---|---|---|---|
   | `pageNum=1&pageSize=1` | 取满 1 行 | 2 | 1 | `totalSupplier` → 真发 COUNT |
   | `pageNum=2&pageSize=2` | 取满 2 行 | 2 | 1 | 同上 |
   | `pageNum=1&pageSize=5` | 4 &lt; 5，首页未满 | 2 | **0** | `content.size()` |
   | `pageNum=1&pageSize=10` | 4 &lt; 10，首页未满 | 2 | **0** | `content.size()` |

   结论有两层，对分片排查都很实用：
   ① 「带 userId 查 1 库 2 表」的一页请求日志是 **2 条数据 SQL + 1 条 COUNT SQL**，而不是 2 + 2；
   ② 本页取不满 `pageSize` 时连 COUNT 都没有，只剩 2 条。所以**靠日志行数判断「有没有额外 COUNT 开销」时，
   必须先用能被填满的 `pageSize` 测一次**，否则会把「被优化掉的 count」误当成框架行为；
   反过来，深分页讨论里常被嫌重的 `pageSize=1` 试探，其实一定会触发 COUNT。
   跳过 COUNT 时 `total` 仍是精确值（未满页说明后面确实没数据），
   但 `totalPages` 会跟着变小，前端用它渲染页码时要留意。
   日志里 COUNT 那条的真实 SQL 形如
   `select count(to1_0.id) from t_travel_order_0 … UNION ALL select count(…) from t_travel_order_1 …`，
   正是 §9.3 合并规则的直观证据。

3. **`AVG` 不能直接二次平均**。`AVG` 的归并需要各分片的 `SUM` 与 `COUNT`，
   框架会自动补写这两列（改写阶段的 projection 增强），但如果你手写
   `AVG(a) + AVG(b)` 这类复杂表达式，可能拿到不符合直觉的结果——
   本模块用 `GET /sharding/api/order/statistics`（SUM/COUNT/AVG）与
   `GET /sharding/api/comment/avg-score`（按月分组 AVG）演示可安全归并的形态。

---

## 13. 分布式主键

### 13.1 为什么分片表不能用 AUTO_INCREMENT

```
t_travel_order_0（ds_0）自增 → 1, 2, 3...
t_travel_order_1（ds_0）自增 → 1, 2, 3...
ds_1 上同样的两张表再各自 1, 2, 3...
```

于是「主键唯一」在每个物理表内成立，但在**逻辑表层面被打破**：`id=1` 会出现 4 次。
后果包括：`selectById(1)` 返回 4 行、按 id 更新影响多行、全局排序/去重失效、数据迁移时主键冲突。

结论：**分片表主键必须由全局唯一的生成器产生**，常见选项：

| 方案 | 优点 | 缺点 |
|---|---|---|
| ShardingSphere `keyGenerators: SNOWFLAKE` | 配置即用、无网络开销、趋势递增 | 依赖时钟，需处理回拨；单进程内 workerId 由 IP 推导 |
| 应用侧雪花（本模块 `com.example.common.utils.Snowflake`） | 广播表等无法走框架生成器的场景也能用 | 需要自己保证机器号唯一 |
| 数据库号段 / Leaf、百度 UidGenerator | 高并发下更稳定 | 引入额外组件 |
| UUID | 无需协调 | 无序 → InnoDB 页分裂严重，**不推荐做主键** |

### 13.2 SNOWFLAKE 结构（面试常问，也是调参依据）

```
0 | 41 位时间戳 | 10 位 workerId | 12 位序列号
```

- 41 位毫秒时间戳 ≈ 69 年；
- 10 位 workerId → 最多 1024 个节点；
- 12 位序列号 → 单节点单毫秒 4096 个 ID。

因此：ID 是 **long 型、趋势递增**（对索引友好）、**能大致反推生成时间**。
JSON 传给前端时注意 JS Number 精度只有 53 位，需要序列化成字符串（本模块 VO 的 id 保持 Long，
若接口要给前端消费，按项目习惯加 `@JsonSerialize(ToStringSerializer)` 或前端按字符串处理）。

### 13.3 与 JPA `GenerationType.IDENTITY` 的配合（本模块最巧的一点）

直觉上「主键由 ShardingSphere 生成」和「JPA 声明 IDENTITY（数据库生成）」是矛盾的，实际却是标准做法：

```java
// BaseEntity
@Id
@GeneratedValue(strategy = GenerationType.IDENTITY)
private Long id;
```

机制串起来：

1. `IDENTITY` 让 Hibernate 生成 **省略主键列** 的 INSERT，并在执行后调用 `getGeneratedKeys()` 回读；
2. ShardingSphere 在改写阶段发现 INSERT 缺少 `keyGenerateStrategy.column`（`id`），
   于是用 SNOWFLAKE 生成主键、把值补进 SQL，并把生成的 ID 包装成 `GeneratedKeysResultSet` 返回；
3. Hibernate 拿到的「数据库自增值」其实是 ShardingSphere 注入的雪花 ID → 实体上 `id` 有值，业务代码零改动。

反向注意：**一旦你把 id 显式写进 INSERT**（例如手工赋值、或用 `@GeneratedValue(strategy = AUTO)`
且实体带非空 id），框架就不再介入主键生成，此时必须自己保证全局唯一。

`TravelOrderServiceImpl#create` 里保留了 `if (null == savedOrder.getId()) throw new BizException(...)`
的兜底校验——这个判空就是上述机制是否真正生效的哨兵：如果哪天有人把实体改成 `ASSIGNED`，
这里会立刻报错，而不是让数据静默落到错误的分片。

### 13.4 分表键与主键同列的隐含收益

本模块 `t_travel_order` 的分表键就是主键 `id`。好处是：只要拿到 id，不用带其他条件也能定位到表；
坏处是：`user_id` 决定库、`id` 决定表，**同一个用户的数据会散落在同库的两张表里**，
按用户查列表需要 UNION 两张表。若想避免，可把分表键也设为 `user_id`（同用户数据集中到一张表），
但会引入热点。这是一个典型的取舍，本模块选择演示「库表分离」这一更常见的形态。

**本模块对应位置**：`entity/BaseEntity`（类头注释详解）、`TravelServiceImpl`（广播表应用侧雪花）、
`TravelOrderServiceImpl#previewNode`（用 `Math.floorMod` 在 Java 侧复算落点）。

---

## 14. Hint 分片：HintManager 与 SQL 注释 Hint

Hint 用于「**分片值不在 SQL 里**」的场景：强制走某库、按机房路由、读写分离强制主库、无分片键的历史表写入。

### 14.1 HintManager：类路径与 API（5.5.3）

```java
import org.apache.shardingsphere.infra.hint.HintManager;   // 注意包名在 infra 下，不是旧版的 api 包
```

| 方法 | 作用 | 备注 |
|---|---|---|
| `static HintManager getInstance()` | 开启 Hint（ThreadLocal） | 当前线程已存在 Hint 时抛 `Hint has previous value, please clear first.` |
| `setDatabaseShardingValue(Comparable)` | 仅分库，**会清空其他 Hint** 并置 `databaseShardingOnly=true` | 之后分表策略被忽略 |
| `addDatabaseShardingValue(String logicTable, Comparable)` | 按逻辑表添加分库值 | 多表 JOIN 场景用这个 |
| `addTableShardingValue(String logicTable, Comparable)` | 按逻辑表添加分表值 | |
| `setWriteRouteOnly()` | 读写分离强制走主库 | |
| `setDataSourceName(String)` | 直接指定数据源名（绕过算法） | |
| `setReadwriteSplittingAuto()` | 取消强制主库，恢复自动路由 | |
| `close()` | 清理 ThreadLocal | **必须调用**，否则污染线程池后续请求 |
| `static isWriteRouteOnly()` / `isDatabaseShardingOnly()` / `getDataSourceName()` | 读取当前 Hint 状态 | 路由引擎与读写分离路由内部就是靠它们判断 |

`HintManager` 内部使用 `TransmittableThreadLocal`，因此配合 TTL 包装的线程池可以跨线程传递；
**普通线程池 / 异步方法里设置 Hint 不会影响其他线程**，`@Async` 中要重新 `getInstance()`。

### 14.2 正确用法：try-with-resources

```java
// TravelRouteLogServiceImpl 的真实写法
try (HintManager hintManager = HintManager.getInstance()) {
    hintManager.addDatabaseShardingValue(LOGIC_TABLE, "ds_1");  // HINT_INLINE 默认表达式：值即数据源名
    hintManager.addTableShardingValue(LOGIC_TABLE, 0);          // 自定义 Hint 算法：值即分表下标
    travelRouteLogDao.save(entity);
}   // close() 自动执行，ThreadLocal 一定被清理
```

### 14.3 SQL 注释 Hint（不改代码，适合 DBA 临时验证）

`SQLHintUtils` 解析的前缀 token 是 `SHARDINGSPHERE_HINT`（别名 `ShardingSphere hint`），
多个键值对用逗号分隔，值为集合时用**空格**分隔：

```sql
/* SHARDINGSPHERE_HINT: SHARDING_DATABASE_VALUE=1 */            INSERT INTO t_travel_route_log ...
/* SHARDINGSPHERE_HINT: T_TRAVEL_ORDER.SHARDING_DATABASE_VALUE=ds_1, SHARDING_TABLE_VALUE=0 */ SELECT ...
/* SHARDINGSPHERE_HINT: WRITE_ROUTE_ONLY=true */                 SELECT ...
/* SHARDINGSPHERE_HINT: DATA_SOURCE_NAME=rw_slave_1 */           SELECT ...
/* SHARDINGSPHERE_HINT: SHADOW=true */                           INSERT INTO t_travel_order ...
/* SHARDINGSPHERE_HINT: DISABLE_AUDIT_NAMES=dml_sharding_conditions */ UPDATE ...
/* SHARDINGSPHERE_HINT: SKIP_SQL_REWRITE=true, SKIP_METADATA_VALIDATE=true */ SELECT ...
```

支持的 key 全集（`SQLHintPropertiesKey`）：`DATA_SOURCE_NAME`、`WRITE_ROUTE_ONLY`、`SKIP_SQL_REWRITE`、
`SKIP_METADATA_VALIDATE`、`DISABLE_AUDIT_NAMES`、`SHARDING_DATABASE_VALUE`、`SHARDING_TABLE_VALUE`、`SHADOW`。
带表名前缀的形式（`表名.SHARDING_DATABASE_VALUE`）与不带前缀的通用形式都可以，源码里两种 key 都会查。

### 14.4 Hint 生效前提（回到第 9 节的结论）

| 期望 | 规则配置要求 |
|---|---|
| 分库由 Hint 决定 | `databaseStrategy: hint` 且分表**不是** standard；若分表也是 hint，则必须两个都 hint 才整体走 hint 分支 |
| 分表由 Hint 决定 | `tableStrategy: hint` |
| 仅分库、不分表 | 库策略 hint + 表策略 `none`（`ShardingConditions#findHintStrategyTables` 明确允许这种组合） |
| 读写分离强制主库 | 与分片策略无关，只需 `setWriteRouteOnly()` 或注释 `WRITE_ROUTE_ONLY=true` |

`HintShardingStrategy.doSharding` 只取 `shardingConditionValues.iterator().next()`，
即**一次路由只消费第一个 Hint 值集合**；需要多值路由时用 `addTableShardingValue` 在同一逻辑表上累加，
而不是指望它遍历多条 WHERE 条件。

**本模块对应位置**：场景一的 `t_travel_route_log`（库表策略均为 hint）、
`TravelRouteLogServiceImpl`（两个演示 + 一个「不设 Hint」对照）、`POST /sharding/api/route-log/precise`、
`POST /sharding/api/route-log/database-only`。

---

## 15. 读写分离

### 15.1 规则结构

```yaml
rules:
  - !READWRITE_SPLITTING
    dataSourceGroups:              # 5.5.x 的字段名，早期文档叫 dataSources，已改名
      travel_rw:
        writeDataSourceName: rw_master
        readDataSourceNames: [rw_slave_0, rw_slave_1]
        transactionalReadQueryStrategy: PRIMARY
        loadBalancerName: round_robin
    loadBalancers:
      round_robin:
        type: ROUND_ROBIN          # 另有 RANDOM、WEIGHT

  # 必须补这一段，否则连表都找不到（见 15.4）
  - !SINGLE
    tables:
      - "*.*"
```

### 15.2 路由决策顺序

读请求选哪个从库，判定顺序（源码：`readwritesplitting/route/qualified/*`）：

```
① SQL 注释 / HintManager 指定了数据源？ → 直接用（setDataSourceName）
② 强制主库？ HintManager.isWriteRouteOnly() → 写库
③ 当前在事务里？ → 按 transactionalReadQueryStrategy 处理
④ 否则 → 交给负载均衡算法在 readDataSourceNames 中选一个
```

`transactionalReadQueryStrategy` 三个取值的真实行为（`QualifiedReadwriteSplittingTransactionalDataSourceRouter`）：

| 取值 | 行为 | 适用 |
|---|---|---|
| `PRIMARY`（默认） | 事务内所有 SELECT 走**主库** | 对一致性敏感，宁可牺牲从库吞吐（本模块采用） |
| `FIXED` | 事务内**首次**读选一个从库并固定复用（缓存在 `ConnectionContext` 的事务上下文里） | 既要减轻主库压力，又要事务内视图一致 |
| `DYNAMIC` | 事务内每次读都重新做负载均衡 | 只读事务且能接受主从延迟 |

负载均衡算法：

- `ROUND_ROBIN`：严格轮询，**最容易肉眼验证**，本模块用它。
- `RANDOM`：随机。
- `WEIGHT`：按权重随机。props 的 key 是从库数据源名，value 是权重数字；
  源码会把各权重**除以总和归一化**，所以写 `2` / `8` 等价于 `0.2` / `0.8`。
  若归一化后的累计概率不等于 1 会抛 `The cumulative weight is calculated incorrectly...`。

### 15.3 主从延迟带来的三类问题与对策

| 问题 | 现象 | 对策 |
|---|---|---|
| 读己之写（read-your-own-write） | 写完立刻查，从库还没同步 → 查不到 | 事务内读走主库（`PRIMARY`）；或写后短时间内强制主库 |
| 幻读/不可重复读 | 事务内两次读结果不同 | `PRIMARY` 或 `FIXED` |
| 主键冲突检测延迟 | 唯一约束冲突在从库不可见 | 涉及唯一性的校验一律走主库 |

强制主库的两种写法：

```java
try (HintManager hintManager = HintManager.getInstance()) {
    hintManager.setWriteRouteOnly();          // 本模块 ReadWriteSplittingServiceImpl 的用法
    ...                                        // 注意：仍然必须 close()
}
```

或 `/* SHARDINGSPHERE_HINT: WRITE_ROUTE_ONLY=true */`。

### 15.4 本案例的一个「假象」说明

真实主从库的数据由 MySQL binlog 复制保证，但本模块的 `sharding_rw_master` / `sharding_rw_slave_0` /
`sharding_rw_slave_1` 是**三个互相独立的库，没有配置复制**。
因此通过应用写入主库的数据不会出现在从库，`/read-twice` 从从库读到的会是空表。
为了把「轮询」变成肉眼可见的现象，提供了 `sql/02-seed-readwrite.sql`：
往三个库分别插入 `remark` 标了来源的行（`row-from-master-*` / `row-from-slave-0-*` / `row-from-slave-1-*`）。
于是：

- `read-twice` 两次读的 remark 在 slave-0 与 slave-1 之间交替 → 轮询生效；
- `read-in-transaction`、`read-force-master` 恒返回 master 行 → 事务策略与强制主库生效。

这是教学环境的必要妥协，理解成本为零，但不要误认为生产也要手工灌从库数据。

### 15.5 只配 READWRITE_SPLITTING 查不到表：表元数据要靠 !SINGLE

`!READWRITE_SPLITTING` 只描述「哪个是写库、哪些是读库」，**它不注册任何表**。
5.5.x 的表元数据由 `!SINGLE` 规则负责加载，缺这一段时逻辑元数据里根本没有 `t_travel_order`，
SQL 在绑定阶段就抛：

```
org.apache.shardingsphere.infra.exception.kernel.metadata.TableNotFoundException: Table or view 't_travel_order' does not exist.
    at org.apache.shardingsphere.infra.binder.engine.segment.dml.from.type.SimpleTableSegmentBinder.checkTableExists(SimpleTableSegmentBinder.java:187)
```

依据 `SingleRuleConfigurationDecorator.decorateTables`：**未显式配置 `tables` 时返回空集合，不会去扫描物理库**。
所以规则文件末尾必须有：

```yaml
  - !SINGLE
    tables:
      - "*.*"
```

写 `"*.*"` 后 `SingleTableDataNodeLoader` 才会把物理表登记为单表。
另一个关键细节：登记前会先经 `PhysicalDataSourceAggregator.getAggregatedDataSources` 聚合，
主从三个库被合并成**一个逻辑数据源 `travel_rw`**——因此日志里 `Actual SQL` 的数据源名是
`rw_master` / `rw_slave_0` / `rw_slave_1` 这类真实名，而单表逻辑上挂在 `travel_rw` 名下，读仍然过负载均衡。

**实测记录（2026-12-08，把 `readwrite-splitting-rule.yaml` 的 `!SINGLE` 段删掉后另起一份 jar 在 9092 端口跑）**：

- 应用**照常启动**：`Started ShardingApplication in 5.21 seconds`，
  连 `数据源自检 : 通过` 都照常打印——自检只执行 `SELECT 1`，不引用任何表（§3.1 末尾那条反向提醒）。
- 调 `GET /api/readwrite/read-twice` 才暴露：日志里**既没有 `Logic SQL` 也没有 `Actual SQL`**
  （绑定失败发生在改写与路由之前，SQL 日志是改写阶段打的），接口返回
  `{"code":500,"message":"报错的服务: springboot-mysql-sharding: ,错误详情: Table or view 't_travel_order' does not exist."}`。
- 这个异常是 ShardingSphere **裸抛**的 `TableNotFoundException`，`GlobalExceptionHandler` 收到的就是它本身，
  没有像 §11 的审计拦截那样被 Spring 包成 `InvalidDataAccessResourceUsageException`——
  所以「错误详情」里直接是框架原文，反而比审计场景更好定位。

同理适用于 §17 的影子库场景（`shadow-rule.yaml` 末尾也配了 `!SINGLE`）。这条也实测过：删掉影子规则的
`!SINGLE` 后，启动与自检依旧正常，`GET /api/shadow/list` 报同一句
`Table or view 't_travel_order' does not exist.`，而 `GET /api/shadow/verify` **照样返回 200**——
因为它走 `DriverManager` 直连，完全不碰逻辑元数据。两个接口一对比，正好把「驱动路径」和「直连路径」区分开。

### 15.6 为什么 Spring Data 的查询方法看不到轮询

`ReadwriteSplittingDataSourceRouter` 判定「是否走事务读策略」的条件是
`connectionContext.getTransactionContext().isInTransaction()`。
而 Spring Data 的 `SimpleJpaRepository` **每个查询方法都带 `@Transactional(readOnly = true)`**，
于是 `travelOrderDao.findAll()` 天然处于事务中 → 命中 `transactionalReadQueryStrategy: PRIMARY` → 回主库，
`ROUND_ROBIN` 一次都轮不到。这不是配置错了，是事务在起作用。

本模块的做法（`ReadWriteSplittingServiceImpl`）：

| 方法 | 事务 | 查询方式 | 预期数据源 |
|---|---|---|---|
| `readTwiceWithoutTransaction` | 无 | `EntityManager.createQuery` | 两次分别落 `rw_slave_0` / `rw_slave_1` |
| `readInsideTransaction` | `@Transactional(readOnly = true)` | `travelOrderDao.findAll()` | 恒为 `rw_master` |
| `readWithWriteRouteOnly` | 无 | 无事务 + `setWriteRouteOnly()` | `rw_master`（证明是 Hint 的功劳而非策略） |

**实测（2026-12-08 以 `dev,readwrite` 启动后逐个调用，只数 `org.apache.shardingsphere.sql` 的日志行）**

| 接口 | Logic / Actual 行数 | 命中的数据源（按日志顺序） |
|---|---|---|
| `GET /api/readwrite/read-twice` | 2 / 2 | `rw_slave_0` → `rw_slave_1`（严格轮询，两次 remark 分别是 `row-from-slave-0-*` / `row-from-slave-1-*`） |
| `GET /api/readwrite/read-in-transaction` | 1 / 1 | `rw_master` |
| `GET /api/readwrite/read-force-master` | 1 / 1 | `rw_master` |
| `POST /api/readwrite/create` | 1 / 1 | `rw_master`（INSERT 恒走写库；主键沿用物理库 `AUTO_INCREMENT`，见 `sql/01-schema.sql` 场景三的建表注释） |
| `GET /api/readwrite/strategy-comparison` | 0 / 0 | 纯文案对比，不查库 |

即：**想演示读负载均衡，必须用非事务查询**；`readWithWriteRouteOnly` 也刻意保持无事务，
否则「回到主库」看不出是 Hint 还是 PRIMARY 造成的。生产上如果大量使用只读事务，
要么接受读主库，要么把 `transactionalReadQueryStrategy` 换成 `FIXED` / `DYNAMIC`。

---

## 16. 数据加密

### 16.1 逻辑列与三类衍生列

加密规则把「应用看到的逻辑列」映射到「物理库里的真实列」。5.5.3 支持三种（`EncryptDerivedColumnSuffix`）：

| 配置项 | 物理列后缀 | 用途 | 内置算法是否支持 |
|---|---|---|---|
| `cipher` | `_CIPHER` | 密文列，等值查询 + 可逆解密 | `AES` ✓ |
| `assistedQuery` | `_ASSISTED` | 摘要列，只用于等值查询（不可逆） | `MD5` ✓ |
| `likeQuery` | `_LIKE` | 支撑 `LIKE` 的专用密文列 | 需自定义/插件算法，`AES`、`MD5` **都标记为不支持** |

一个逻辑列可以同时配 `cipher` 和 `assistedQuery`（本模块的 `phone`）。

内置算法只有两个（`shardingsphere-encrypt-core:5.5.3` 的 SPI 注册表）：

| type | 实现类 | props | `EncryptAlgorithmMetaData(reversible, deterministic, supportLike)` |
|---|---|---|---|
| `AES` | `AESEncryptAlgorithm` | `aes-key-value`、`digest-algorithm-name` | `(true, true, false)` |
| `MD5` | `MD5AssistedEncryptAlgorithm` | `salt` | `(false, true, false)` |

- `deterministic=true` 意味着同一明文永远得到同一密文，**等值查询才可能命中**。
  如果换成每次随机 IV 的加密模式，密文不同 → WHERE 条件永远查不到数据。
- `MD5.decrypt()` 直接抛 `UnsupportedOperationException`，因此它只能配在 `assistedQuery` 上；
  配到 `cipher` 上会被 `EncryptRule` 校验拦下（`MismatchedEncryptAlgorithmTypeException`）。
- 国密 `SM3` / `SM4` 在**独立插件包**（`shardingsphere-encrypt-sm`，且未随 5.5.3 发布到本地仓库），
  本模块未引入。要自定义加密算法，实现 `org.apache.shardingsphere.encrypt.spi.EncryptAlgorithm`
  并注册到 `META-INF/services/org.apache.shardingsphere.encrypt.spi.EncryptAlgorithm`。

### 16.2 SQL 是如何被改写的

```sql
-- 写入：Logic
INSERT INTO t_travel_customer (real_name, phone, id_card, ...) VALUES (?, ?, ?, ...)
-- 落库：Actual（框架自动补齐衍生列）
INSERT INTO t_travel_customer (real_name_cipher, phone_cipher, phone_assisted, id_card_cipher, ...)
VALUES (AES(明文), AES(明文), MD5(明文), AES(明文), ...)

-- 查询：Logic
SELECT real_name, phone FROM t_travel_customer WHERE phone = ?
-- 改写：Actual —— 有辅助查询列时等值条件优先走摘要列（EncryptPredicateParameterRewriter）
SELECT real_name_cipher, phone_cipher FROM t_travel_customer WHERE phone_assisted = ?
```

**结果是自动解密的**。5.5.x 在归并阶段用 `EncryptMergedResult#getValue` 判断该列是否是加密逻辑列，
是则调用加密器的 `decrypt()`。所以业务代码「只见明文」，一行加密代码都不用写——这正是透明加密的价值。

想拿到密文必须**绕开 ShardingSphere 驱动**：加密规则的逻辑元数据只暴露明文逻辑列，
`*_cipher` / `*_assisted` 这些物理列在元数据里根本不存在，走驱动直查会得到

```
org.apache.shardingsphere.infra.exception.kernel.metadata.ColumnNotFoundException:
Unknown column 'real_name_cipher' in 'field list'.
```

（文案长得像 MySQL 1054，但它是**框架抛的**，容易误判成「物理库缺列」。）
本模块 `TravelCustomerServiceImpl#fillCipherSnapshot` 用 `DriverManager` **直连物理库**读这四列，
连接串配在 `application-encrypt.yml` 的 `tutorial.encrypt.jdbc-url`（不走 `spring.datasource`），
用来向学习者证明「库里确实没有明文」。

**实测记录（2026-12-08 以 `dev,encrypt` 启动，逐个调用统计 `org.apache.shardingsphere.sql` 的日志行）**

改写是「逐列替换 + 加 `AS` 别名」，`GET /api/customer/detail?id=1` 的日志原文：

```
Actual SQL: encrypt_ds ::: select tc1_0.id, …, tc1_0.`id_card_cipher` AS id_card, …,
             tc1_0.`phone_cipher` AS phone, …, tc1_0.`real_name_cipher` AS real_name
             from t_travel_customer tc1_0 where tc1_0.id=? ::: [1]
```

- 等值条件改写到哪一列，取决于该列配了哪种衍生列：
  `GET /api/customer/phone?phone=13800001111` → ``where tc1_0.`phone_assisted`=? ::: [35bd22cc81fde49f62fe813bf55e2a7f]``（配了 `assistedQuery`，走 MD5 摘要）；
  `GET /api/customer/name?realName=赵静华` → ``where tc1_0.`real_name_cipher`=? ::: [69C38KfXhjWX1swvZhq3bQ==]``（只配 `cipher`，走 AES 密文）。
  这两个参数值与 `detail` 返回的密文快照逐字符相同——「条件被改写到哪个列」没有比这更直证的看法。
- 每个查询接口都是 1 行 `Logic` + 1 行 `Actual`（单库无分片），返回体却是**明文**，
  说明 `EncryptMergedResult` 的自动解密生效。
- 把 `tutorial.encrypt.jdbc-url` 临时换成驱动地址 `jdbc:shardingsphere:classpath:sharding/encrypt-rule.yaml`
  再调 `detail`，出参里就是 `_error: "ColumnNotFoundException: Unknown column 'real_name_cipher' in 'field list'."`，
  而且这条语句**连 `Logic SQL` 都不打印**（失败在绑定阶段，见 §3.1 最后一条提醒）。

两个下划线开头的键是接口自带的说明，别当成数据列：

- `POST /api/customer/create` 在事务内取快照，读不到自己未提交的行，返回
  `cipherPreview: {"_note": "密文快照为空是正常的：create 仍处于事务中，而快照走的是另一个物理库连接…"}`；
- `GET /api/customer/detail?id=` 事务已提交，返回四个密文列 + `_source`（写明「直连物理库读取，不走 ShardingSphere 数据源」）。

即：**要看密文以 `detail` 为准，`create` 的返回体为空属正常**。

### 16.3 能力边界（设计前必须确认）

| 操作 | 加密列能否使用 | 依据 |
|---|---|---|
| `=` / `IN` 等值 | ✅（需确定性算法；有 assistedQuery 时走摘要列） | 源码改写逻辑 |
| `LIKE` / `NOT LIKE` | ❌，直接抛异常，除非配 `likeQuery` 或算法 `supportLike=true` | 两道防线都会抛 `MissingMatchedEncryptQueryAlgorithmException`：检查阶段的 `EncryptPredicateColumnSupportedChecker#check` 与改写阶段的 `EncryptPredicateParameterRewriter#getEncryptedLikeValues`（字节码里各有一个抛该异常的 lambda）。文案 “Column 'phone' of table 't_travel_customer' is not configured with LIKE query algorithm.” |
| `>` `<` `BETWEEN` | ❌ 语义无意义 | 密文无序 |
| `ORDER BY` / `GROUP BY` | ⚠️ 语法可过，但排序/分组基于密文，结果无业务意义 | 改写只替换列名 |
| 函数、`CAST` | ❌ 不支持 | 同理 |

`GET /sharding/api/customer/like-demo` 就是用来触发这个异常的，接口把异常类名、消息和结论一起返回，
让「查不了」这件事本身成为可见的教学输出。实测返回（2026-12-08）：

```json
{"查询条件":"phone like '138%'","返回行数":-1,
 "异常":"JpaSystemException: Column 'phone' of table 't_travel_customer' is not configured with LIKE query algorithm.",
 "结论":"框架在 SQL 改写阶段直接拒绝：加密列只支持等值查询，LIKE 需要额外配置 LIKE 查询算法；抛错发生在 Logic SQL 打印之前，所以日志里看不到这条语句的 Logic/Actual SQL",
 "建议":"需要模糊检索时，另建明文脱敏索引列（如手机号前 3 位明文 + 后 4 位明文）或使用支持密文检索的算法"}
```

同时日志里多出一行 `WARN o.h.engine.jdbc.spi.SqlExceptionHelper : SQL Error: 21005, SQLState: HY000`，
而该请求新增的 `Logic SQL` / `Actual SQL` 行数都是 **0**（§9.3 的「0 行」情形）。

关于 LIKE 被拒有三个实测细节值得记下来：

1. 抛错点在 `KernelProcessor#logSQL` **之前**（检查阶段 `EncryptPredicateColumnSupportedChecker`
   或改写阶段 `EncryptPredicateParameterRewriter`，两处都装了同一个异常），
   所以日志里完全找不到这条语句——排查时不要指望 SQL 日志。
2. 异常带 `SQLState` HY000、vendor code **21005**；经 JPA 调用时最外层是 `JpaSystemException`，
   真正有用的是最内层那句，`TravelCustomerServiceImpl#rootMessage` 专门沿 cause 链取它。
3. 想让它通过需要**同时**满足两件事：列上配 `likeQuery` 衍生列 + 所选算法的
   `EncryptAlgorithmMetaData.supportLike = true`。5.5.3 的 encrypt-core SPI 只注册了
   `AESEncryptAlgorithm` 与 `MD5AssistedEncryptAlgorithm`，两者 `supportLike` 均为 `false`，
   且本地仓库没有可用的 LIKE 插件包——所以本模块把它做成「按设计就该失败」的边界演示。

### 16.4 工程建议

1. **摘要列 + 密文列双写**是最常见的组合（本模块采用）：密文可逆给业务展示，摘要不可逆用于检索，
   即使 AES 密钥泄露，攻击者也难用摘要列反推手机号。
2. 密钥**必须**由 KMS / 配置中心下发。本模块 YAML 里的 `aes-key-value` 是**学习用示例值**，
   生产环境不得照抄，也不得提交真实密钥到 Git。
3. 需要模糊检索时，另建**明文脱敏索引列**（如手机号前 3 后 4）或引入搜索引擎，不要指望密文 LIKE。
4. 存量数据要迁移：`UPDATE ... SET x_cipher = AES(x)`，务必分批 + 双写过渡，
   避免一次性长事务锁表。

---

## 17. 影子库（全链路压测）

### 17.1 5.5.x 的影子是「库级」

```yaml
rules:
  - !SHADOW
    dataSources:                    # 影子映射组：生产库 → 影子库
      travel_shadow_group:
        productionDataSourceName: ds_prod
        shadowDataSourceName: ds_shadow
    shadowAlgorithms:
      stress_tag_value_match:
        type: VALUE_MATCH
        props:
          column: stress_tag
          value: "1"
          operation: insert
    tables:
      t_travel_order:
        dataSourceNames: [travel_shadow_group]   # 写「映射组名」，不是 ds_prod！
        shadowAlgorithmNames: [stress_tag_value_match]

  # 与读写分离同理：!SHADOW 不注册表元数据，必须补 !SINGLE，否则 SQL 绑定阶段抛 TableNotFoundException
  - !SINGLE
    tables:
      - "*.*"
```

`dataSourceNames` 这一点最容易写错：
`ShadowRuleConfigurationChecker.checkShadowTableDataSourcesReferences` 拿
`tables[*].dataSourceNames` 与 `ShadowDataSourceConfiguration::getName`（也就是上面 `dataSources:` 的 key，
即**映射组名**）比对，写成生产数据源名会在**首次取连接**时抛
（本模块实测：应用照样启动成功，症状是「数据源自检 : 失败」+ 接口 500，见 §3.1）

```
ShadowDataSourceMappingNotFoundException: No available shadow data sources mappings in shadow table 't_travel_order'.
```

校验通过后，框架再用该组里的 `productionDataSourceName -> shadowDataSourceName` 完成整库切换。

早期版本（5.2 及以前）的「影子表」写法（`shadowTablePrefix: t_shadow_`）在 5.5 已移除，
现在只有「影子数据源」模型：**命中影子规则的 SQL 整条切到影子库执行**，表名不变。
影子库的表结构必须与生产库完全一致。

### 17.2 三种判定算法（`shadow-core:5.5.3` 注册的 SPI）

| type | props | 判定逻辑 | 备注 |
|---|---|---|---|
| `VALUE_MATCH` | `column`、`value`、`operation`（三者均必填） | 指定列的值 `String.valueOf(value).equals(配置的 value)` | 实现类 `ColumnValueMatchedShadowAlgorithm`（初始化报错时日志里显示的就是它）；比较前会做类型校验（`ColumnShadowValueValidator`） |
| `REGEX_MATCH` | `column`、`regex`、`operation` | 值匹配正则 | |
| `SQL_HINT` | 无 | 由 SQL 注释 `/* SHARDINGSPHERE_HINT: SHADOW=true */` 决定 | 实现 `HintShadowAlgorithm<Boolean>`，读 `HintValueContext.isShadow()` |

`operation` 取值大小写不敏感，只能是 `select | insert | update | delete`，
填别的值在**算法初始化**时就抛（本模块实测：把 `operation: insert` 改成 `write` 后另起一份 jar，
应用照常 `Started ShardingApplication`，只是数据源自检变红、接口全 500，症状归属见 §3.1）：

```
AlgorithmInitializationException: Algorithm 'ColumnValueMatchedShadowAlgorithm' initialization failed,
reason is: Column shadow algorithm operation must be one of [select, insert, update, delete].
```

**关键推论**：本模块配的是 `operation: insert`，因此只有 INSERT 会被判定，
SELECT 永远走生产库——这就是 `GET /sharding/api/shadow/list` 查不到压测数据的原因，
也是「影子数据不污染业务查询」这一需求的标准实现方式。

实测对照（2026-12-08，`dev,shadow`）：`POST /api/shadow/create?userId=9001&stressTag=1` 打印的是
`Actual SQL: ds_shadow ::: insert into t_travel_order …`；紧接着 `GET /api/shadow/list`
只有 `Actual SQL: ds_prod ::: select …` 一行，返回体里 id=2 的金额是生产库的 88.00，
影子库里同 id 的 99.00 完全看不见。两库各插一行后用 `/verify` 数行数，正好 2 : 2。

> `create` 的 `userId` 与 `stressTag` 都是必传的 query 参数（`@RequestParam` 默认 `required = true`）。
> 少了 `userId` 会被 Spring 直接拒掉，请求到不了服务层，SQL 日志 0 行、库里也不会多行。实测（2026-12-08）：
>
> ```
> POST /sharding/api/shadow/create?stressTag=1        → HTTP 400
> {"type":"about:blank","title":"Bad Request","status":400,
>  "detail":"Required parameter 'userId' is not present.","instance":"/sharding/api/shadow/create"}
> ```
>
> 顺带一个容易忽略的差异：**参数级错误不走 `ResultBody`**。starter 的
> `GlobalExceptionHandler extends ResponseEntityExceptionHandler`，`MissingServletRequestParameterException`
> 由父类的默认分支接住并渲染成 `ProblemDetail`（`about:blank` 那套字段），没有被改写成统一返回体。
> 也就是说，`{"code":500,"message":"报错的服务: …"}` 只覆盖被 `@ExceptionHandler` 显式接管的那些异常
> （`BizException`、`MethodArgumentTypeMismatchException`、服务层抛出的框架异常等）；
> 必传参数缺失这一类落到父类默认分支，要用 4xx + `detail` 判断。
> 本模块 `t_travel_order.user_id` 是 `NOT NULL`，所以也不接受从请求体里省掉它。

判定顺序上，`ShadowDataSourceMappingsRetrieverFactory` 会根据是否使用 hint 走不同 retriever，
`ShadowDMLStatementDataSourceMappingsRetriever` 用 `operationType` 与 `isShadow()` 组合决定是否切换。

### 17.3 怎么证明影子库真的收到了数据

因为读请求不会进影子库，**通过应用的数据源无法验证压测写入**。本模块的做法是
`ShadowDatabaseServiceImpl#verifyPhysicalDatabases`：用 `DriverManager` **直连**生产库和影子库各做一次
`select count(*)`，把两个行数一起返回（直连地址配在 `application-shadow.yml` 的 `tutorial.shadow.*`）。

接口演示：

```bash
# query 参数决定路由，body 只补其余列；travel_id / travel_date 在 DDL 里是 NOT NULL，不能省
curl -X POST "http://127.0.0.1:9090/sharding/api/shadow/create?userId=9001&stressTag=0" \
     -H "Content-Type: application/json" \
     -d '{"travelId":1,"travelDate":"2026-01-01","totalAmount":88.00,"remark":"normal"}'
     # → 只增加 sharding_shadow_prod 的行数

curl -X POST "http://127.0.0.1:9090/sharding/api/shadow/create?userId=9001&stressTag=1" \
     -H "Content-Type: application/json" \
     -d '{"travelId":1,"travelDate":"2026-01-01","totalAmount":99.00,"remark":"stress"}'
     # → 只增加 sharding_shadow_test 的行数

curl "http://127.0.0.1:9090/sharding/api/shadow/verify"   # → 两个库的行数对比
```

配套的日志行数实测（2026-12-08，只数 `org.apache.shardingsphere.sql` 的行）：

| 接口 | Logic / Actual | 数据源 | 看点 |
|---|---|---|---|
| `POST /api/shadow/create?stressTag=0&userId=…` | 1 / 1 | `ds_prod` | 未命中判定，留在生产库 |
| `POST /api/shadow/create?stressTag=1&userId=…` | 1 / 1 | **`ds_shadow`** | 命中 `VALUE_MATCH`，整条 SQL 切库，表名不变 |
| `GET /api/shadow/list` | 1 / 1 | `ds_prod` | SELECT 不参与判定，压测行查不到 |
| `GET /api/shadow/verify` | **0 / 0** | —— | 两条 `select count(*)` 走 `DriverManager` 直连，绕开了驱动，所以 SQL 日志一行都不增——这正是「直连取证」的自证 |

### 17.4 生产落地要点

- 影子库要独立实例（否则压测把生产 IO 打满，失去意义），数据可以按「按比例造数」脚本预置。
- 压测标记要贯穿全链路（HTTP header → MQ 消息 → DB 列），任一环节丢失就写进生产库。
- 影子库通常配合「只写不读」策略，压测结束后整库 truncate，比逐表清理容易得多。

---

## 18. 进阶专题：本模块未实现但必须知道的机制

这些内容超出「分库分表入门」范围，这里只给出正确的心智模型和查阅入口，避免形成误解：

1. **分布式事务**。多库写默认**没有**跨库事务保证（各库各自提交）。ShardingSphere 提供
   `props: transaction.type: LOCAL | XA | BASE`：XA 需引入 Atomikos / Narayana，
   BASE 需引入 Seata。本模块的多表写入刻意通过「同一分片 + 应用层顺序写 + 失败补偿」规避，
   没有引入事务管理器——学习阶段先建立「跨库写不原子」的警觉，比配一个 XA 更重要。
2. **弹性扩容 / 数据迁移**。改分片数会让大部分数据落点变化，需要
   `!DISTSQL: RESHARDING TABLE RULE ...`（Proxy）配合数据搬迁与一致性校验，
   或直接用一致性哈希减少迁移量。JDBC 模式下也可以做，但运维入口主要在 Proxy。
3. **DistSQL**。Proxy 提供的 SQL 风格规则管理语言（`CREATE SHARDING TABLE RULE ...`），
   可以在不停机的前提下增删规则。驱动模式没有这个入口，规则来自 YAML / 元数据中心。
4. **元数据中心（Cluster 模式）**。`mode: type: Cluster, repository: type: ZooKeeper/PostgreSQL`
   时规则持久化在远端，多个实例共享；本模块用 Standalone 是为省去外部依赖。
5. **联邦查询与跨库 JOIN**。不相关表跨库 JOIN 只能全路由 + 内存归并，代价高；
   实践做法是「绑定表 + 广播表 + 冗余字段」，让 JOIN 尽量本地化。
6. **异构库 / 多数据源类型**。同一逻辑库可以混挂 MySQL 与 PostgreSQL，SQL 方言由
   `databaseName` + connector 处理；分片场景一般不混用。
7. **连接池与 `max_connections`**。分片数 × 每实例连接池 = 数据库侧总连接数，
   扩容分片时最容易忽略的容量问题。本模块每个场景只 2~3 个数据源，Hikari 默认 10 连接，无压力。

---

## 19. 排错速查表

| 现象 / 报错 | 根因 | 处置 |
|---|---|---|
| `Cannot load SPI implementation: XXX` | `type` 写错（含大小写）或忘了 SPI 注册文件 | 对照 `getType()`；检查 `META-INF/services/org.apache.shardingsphere.sharding.spi.ShardingAlgorithm` |
| `Algorithm 'ModShardingAlgorithm' initialization failed ... can not use auto sharding algorithm`（AUTO_SHARDING_ALGORITHM_INIT_ERROR） | 自动分表算法（MOD / HASH_MOD / AUTO_INTERVAL / VOLUME_RANGE / BOUNDARY_RANGE）被配在 `tables:` 段 | 要么把该表改到 `autoTables:`（分库会退化为全路由，见 §7.2），要么换成只实现 `StandardShardingAlgorithm` 的算法——本模块用自定义 `ABS_MOD`，见 §7.3 |
| `Table 'xxx.t_travel_order_0' doesn't exist` | 物理表没建全，或 `actualDataNodes` 写多了节点 | 执行 `sql/01-schema.sql`；核对枚举的节点名 |
| `autoTables` 声明了 `databaseStrategy` 却不生效 / 同一条 INSERT 落进所有分库 | autoTables 的分库策略被写死为 `NoneShardingStrategyConfiguration`（返回全部数据源） | 需要按分片键分库就改用 `tables:` + 非自动算法，见 §7.2、§7.3 |
| `Sharding column 'user_id' cannot be null` | DML（**含 SELECT**）缺分片键，命中分片审计 | SQL 补分片键；确需全表操作时临时用 `DISABLE_AUDIT_NAMES` 注释 Hint（名字要小写，见 §11） |
| 内联 Hint 关了审计却仍被拦 | Hint 值与 `each.toLowerCase()` 比较，写大写不生效 | `auditorNames` 与 Hint 值统一小写 |
| HintManager `Hint has previous value, please clear first.` | 上一处代码没 `close()`，ThreadLocal 残留 | 一律 try-with-resources；排查异步线程与拦截器里的 Hint |
| Hint 设了却不生效 | 该表的分库/分表策略不是 hint（见 §9 结论 1、2） | 把需要 Hint 的表两个策略都配成 hint，或换用带 hint 策略的表 |
| inline 算法 range 查询报错 | 未开 `allow-range-query-with-inline-sharding` | 开之（但会退化为全路由），或换 MOD/INTERVAL/自定义算法 |
| `Actual SQL` 行数比「节点数」少 | 同库多表被合并成一条 UNION ALL（见 §9.3） | 正常现象；要逐节点对照就设 `max-union-size-per-datasource: 1` |
| 开了 `sql-show` 却没有 SQL 日志，且把 `logging.level.ShardingSphere-SQL` 设成 debug 也没用 | 5.5.x 的 logger 名是 `org.apache.shardingsphere.sql` | 改对 logger 名（本模块 `application-dev.yml` 已按此配置） |
| 规则明明写错（绑定不同构 / 影子映射组名 / 自动算法配在 `tables:`），应用却照常启动 | 规则是在**首次取连接**时才校验的，而 Hibernate 的元数据探测把失败降级成了 `HHH000342` WARN（见 §3.1） | 以 `ShardingTutorialStartupReporter` 的「数据源自检 : 失败 —— …」日志为准；此时所有接口都是 `code:500`，别把「进程活着」当成「规则合法」 |
| `TableNotFoundException: Table or view 't_travel_order' does not exist.` | 规则里只有 `!READWRITE_SPLITTING` / `!SHADOW`，缺 `!SINGLE` 表元数据 | 规则文件补一段 `!SINGLE`（`tables: ["*.*"]`），见 §15.5。注意此时**启动与数据源自检都是绿的**（自检跑 `SELECT 1` 不碰表），且日志里没有 Logic/Actual SQL |
| `ShadowDataSourceMappingNotFoundException: No available shadow data sources mappings in shadow table 't_travel_order'.` | `tables[*].dataSourceNames` 写成了生产数据源名 | 改成 `!SHADOW dataSources:` 的**映射组名**，见 §17.1 |
| `ColumnNotFoundException: Unknown column 'real_name_cipher' in 'field list'.` | 密文列不属于逻辑元数据，走驱动查不到 | 直连物理库读取，见 §16.2 |
| `POST /api/customer/create` 的 `cipherPreview` 只有 `_note`、没有密文 | 快照走另一个连接，而 create 还在事务里，读不到未提交的行 | 事务提交后调 `GET /api/customer/detail?id=`（返回密文四列 + `_source`），见 §16.2 |
| `Algorithm 'ColumnValueMatchedShadowAlgorithm' initialization failed ...` | 影子算法 `operation` 填了 `select/insert/update/delete` 之外的值 | 改成四个合法值之一（大小写不敏感），见 §17.2；同样是「启动不报错、自检才红」的一类 |
| 加密列查不到数据 | 算法非确定性（每次密文不同）或 LIKE 不支持 | 用确定性算法；LIKE 需 `likeQuery` 且算法 `supportLike=true`，见 §16.3 |
| `Failed to decrypt the ciphertext ... ` | 库里存的是明文/别的密钥的密文，却当密文解 | 核对 `aes-key-value` 与数据来源；清理脏数据 |
| 读写分离「写主读从」数据不一致 | 主从延迟 | 事务读策略改 `PRIMARY`，或强制主库 |
| 从库读到空结果（本案例） | 三库之间没配复制 | 先执行 `sql/02-seed-readwrite.sql` |
| 读写分离永远读主库、看不出轮询 | Spring Data 查询方法自带 `@Transactional(readOnly = true)` → 命中 PRIMARY | 用非事务查询（`EntityManager`）演示，见 §15.6 |
| 影子库写了但查不到 | `operation` 只配了 insert，读不路由影子库 | 符合预期；要验证影子数据请直连影子库 |
| 分页 total 与数据不符 | 归并前各分片各自 LIMIT | 让查询带分片键，或接受框架的「每片多取 + 内存归并」代价 |
| 业务异常（`BizException`）变成 HTTP 500 + Spring 默认错误体 | 模块只扫描自己的包，`springboot-starter-web` 没有自动装配清单 | 启动类 `@Import({GlobalExceptionHandler.class, ValidationExceptionHandle.class})`，见 README §6 |
| 启动时报 YAML 解析失败但看不出问题 | `!TAG`、缩进/空格错误，或误用 `//` 注释（YAML 只认 `#`，`//` 会把值解析坏） | 先跑 `bash scripts/check-yaml.sh` 做语法检查 |
| 修改规则 YAML 后行为没变 | IDE 跑的是 `target/classes` 里的旧副本 | 重新 `mvn compile` 或让 IDE 重新构建 |
| `java -jar target/xxx.jar` 跑着，重新执行 `mvn clean install` 之后开始冒 `NoClassDefFoundError: ch/qos/logback/classic/spi/ThrowableProxy`、`com/mysql/cj/protocol/ExportControlled`，普通请求仍 200、错误路径却挂住 | 可执行 jar 是**按需从 jar 里读 class** 的，`clean` 把正在运行的那个文件删掉后，尚未加载的类就再也读不到（已加载的不受影响，所以症状是「一半能用」） | 重启进程即可；本模块实测（2026-12-08，PID 51191）：改代码后 `mvn -o clean install -pl springboot-mysql-sharding` 会让旧实例进入这种半残状态。要么先停实例再构建，要么用 `cp target/xxx.jar /tmp/ && java -jar /tmp/xxx.jar` 把运行副本与构建产物分开 |

---

## 20. 自测题

能不看资料答出来，说明这块知识已经拿稳了：

1. `actualDataNodes` 写 4 个节点，只带 `user_id = ?` 时命中 2 个节点，为什么 `Actual SQL` 只打印了 1 条？
   列出至少 4 种会让这种合并失效的语句特征。
2. 为什么分片表的主键不能用 MySQL 的 `AUTO_INCREMENT`？JPA 里却写了 `GenerationType.IDENTITY`，矛盾吗？
3. `t_travel_order` 用取余算法（`ABS_MOD`）分库，给它设置 `HintManager.setDatabaseShardingValue(1)`，会生效吗？为什么？
4. 为什么内置 `MOD` 不能配在 `tables:` 段？框架靠什么判断？本模块的替代方案是什么？
5. `autoTables` 段填两个 `actualDataSources` 会发生什么？从源码角度解释。
6. 绑定表的三个成立条件是什么？不满足时会发生什么（正确性 / 性能各怎么说）？
7. 广播表的写入和读取分别下发到几个分片？为什么广播表不能用自增主键？
8. 跨分片 `LIMIT 100000, 10` 的真实代价是什么？给出两种改造方案。
9. `transactionalReadQueryStrategy` 的三个取值分别怎么决策？如果你的业务大量使用
   `@Transactional(readOnly = true)`，你会选哪个？
10. 加密逻辑列的等值查询为什么能命中？改成 `LIKE '138%'` 为什么不行，会抛什么异常？
11. `SELECT real_name FROM t_travel_customer` 返回的是明文还是密文？谁做的转换？
12. 影子库里 `operation: insert` 会带来什么「查不到」的现象？如何验证数据真的写进去了？
13. 内置 `MOD` 和自己写 `value % count` 在 `count=3、value=-4` 时结果分别是什么？为什么这个差异重要？
14. 什么情况下你会选 ShardingSphere-Proxy 而不是 JDBC 模式？混用时要特别注意什么？
15. 分片审计会不会拦截「不带分片键的 SELECT」？依据是哪个 `instanceof` 判断？
16. 只配 `!READWRITE_SPLITTING`（或只配 `!SHADOW`）为什么启动后查不到表？该补哪一段规则？
17. `!SHADOW` 的 `tables[*].dataSourceNames` 该填生产数据源名还是映射组名？写错报什么异常？
18. `sql-simple: true` 打印出来的数字，等于命中的物理节点数吗？为什么？
19. 把明细表的分表算法换成行为等价但 `type` 不同的算法，应用会启动失败吗？日志里会出现哪几行关键提示？
20. 同样是「带 userId 查 1 库 2 表」的分页接口，为什么 `pageSize=1` 的日志比 `pageSize=10` 多一条 SQL？
21. `Logic SQL` 与 `Actual SQL` 是在流程的哪一步一起打印的？为什么「SQL 日志里找不到这条语句」
    并不等于「没连数据库」？举出本模块三个这样的例子。
22. 影子场景删掉 `!SINGLE` 后，`/api/shadow/list` 与 `/api/shadow/verify` 的表现为什么相反？
    这说明两条读取路径有什么本质区别？
23. 加密场景 `/api/customer/phone` 与 `/api/customer/name` 的等值条件分别被改写到哪个物理列？
    只靠日志怎么证明（提示：看 `:::` 后面的参数值和另一个接口的返回体）？

---

## 21. 概念 → 文件 → 接口 索引

| 概念 | 规则/代码位置 | 验证接口（base：`http://localhost:9090/sharding`） |
|---|---|---|
| 驱动模式接入 | `application.yml`、`application-{场景}.yml` | 首次取连接时验证；以 `ShardingTutorialStartupReporter` 的「数据源自检」日志为准（§3.1） |
| 规则校验的暴露时机 | `config/ShardingTutorialStartupReporter#checkDataSource` | 故意写错规则后看日志：`HHH000342` + 「数据源自检 : 失败」（§3.1 有三种实测） |
| 分库 + 分表 + 精准路由 | `sharding/sharding-rule.yaml` | `POST /api/order/create`、`GET /api/order/detail` |
| 半精准（只带库键） | 同上 | `GET /api/order/user/{userId}` |
| 全路由（无分片键） | 同上 | `GET /api/order/status/{orderStatus}` |
| 非分片键的范围查询（全路由） | `TravelOrderDao#findByTravelDateBetween` | `GET /api/order/range`（`travel_date` 不是分片键 → 4 节点） |
| 真正的范围分片（逐月裁剪） | `algorithm/CommentMonthTableShardingAlgorithm` 的 range 分支 | `GET /api/comment/range` |
| 节点数 ≠ 日志行数（同库 UNION ALL） | `RouteSQLRewriteEngine`，见 §9.3 | 对比 `GET /api/order/user/1`（2 节点 1 行）与 `POST /api/order/page`（2 节点 2 行）；场景二 `GET /api/comment/user/1`（3 张月表 1 行） |
| 聚合的加权归并（不是各片均值再平均） | 改写补 `AVG_DERIVED_COUNT_0` / `AVG_DERIVED_SUM_0` | `GET /api/comment/avg-score`，见 §9.3 场景二实测 |
| 跨分片分页 | `TravelOrderDao#findByUserIdOrderByCreatedTimeDesc` | `POST /api/order/page` |
| COUNT 何时被跳过 | `PageableExecutionUtils.getPage`（spring-data-commons:3.5.13） | `POST /api/order/page` 对比 `pageSize=1`（发 COUNT）与 `pageSize=10`（不发），见 §12 |
| 聚合归并 | `TravelOrderDao#statistics/groupAmountByUser` | `GET /api/order/statistics`、`GET /api/order/group` |
| 绑定表 | `bindingTables` | `GET /api/order/join/items` |
| 广播表 | `!BROADCAST` | `POST /api/travel/save`、`GET /api/order/join/travel` |
| 分布式主键 | `keyGenerators: SNOWFLAKE` + `entity/BaseEntity` | `POST /api/order/create` 返回的 id |
| 分片审计（拦 DML **含 SELECT**） | `t_travel_invoice` 的 `auditStrategy` + `auditors:` | `GET /api/invoice/audit-compare`（一次被拦、一次 Hint 放行） |
| 表元数据 `!SINGLE` | `readwrite-splitting-rule.yaml`、`shadow-rule.yaml` 末尾 | 去掉该段后应用照常启动、自检仍绿，第一条碰表的 SQL 才报 `TableNotFoundException`；影子场景 `/verify` 因直连不受影响（§15.5） |
| SQL 日志的打印时机（0 行的三种情形） | `KernelProcessor#generateExecutionContext`：check → route → rewrite → logSQL | 审计拦截（§11）、缺 `!SINGLE`（§15.5）、加密列 LIKE（§16.3）都没有 Logic/Actual 行 |
| Hint 分片 | `t_travel_route_log` 的 hint 策略 | `POST /api/route-log/precise`、`POST /api/route-log/database-only` |
| 自定义 Standard 算法 | `algorithm/UserIdAbsModDatabaseShardingAlgorithm` | 场景二全部接口 |
| 自定义日期分表算法 | `algorithm/CommentMonthTableShardingAlgorithm` | `GET /api/comment/precise`、`GET /api/comment/range`、`GET /api/comment/preview` |
| 自定义 Hint 算法 | `algorithm/RouteLogTableHintShardingAlgorithm` | `POST /api/route-log/*` |
| 读写分离 + 轮询 | `sharding/readwrite-splitting-rule.yaml` | `GET /api/readwrite/read-twice` |
| 事务读策略 | `transactionalReadQueryStrategy: PRIMARY` | `GET /api/readwrite/read-in-transaction`、`GET /api/readwrite/strategy-comparison` |
| 强制主库 | `HintManager#setWriteRouteOnly` | `GET /api/readwrite/read-force-master` |
| 字段加密 | `sharding/encrypt-rule.yaml` | `POST /api/customer/create`、`GET /api/customer/detail` |
| 密文列取证 | `TravelCustomerServiceImpl#fillCipherSnapshot` | `GET /api/customer/detail?id=` 的 `cipherPreview` |
| 加密列能力边界 | `TravelCustomerDao#findByPhoneStartingWith` | `GET /api/customer/like-demo?prefix=138` |
| 影子库 | `sharding/shadow-rule.yaml` | `POST /api/shadow/create?stressTag=1`、`GET /api/shadow/verify` |
| 场景导览 | `enums/TutorialScenario`、`TutorialGuideServiceImpl` | `GET /api/tutorial/guide`、`GET /api/tutorial/current` |

---

## 附：官方资料入口

- 官方文档站（中文，含 5.5 特性与 SQL 方言说明）：https://shardingsphere.apache.org/document/current/cn/overview/
- 源码（核对本文结论时最直接）：https://github.com/apache/shardingsphere ，对应 tag `v5.5.3`
- 本机已下载的 5.5.3 sources jar：`/Users/zhaojh/soft/repository/maven_repository/org/apache/shardingsphere/*`
  （IDEA 里对任意 ShardingSphere 类 `Ctrl+Click` 若提示无源码，可 Attach 这些 sources jar）
