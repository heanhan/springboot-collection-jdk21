# ELK 新手学习指南

> 基于本项目真实环境（`172.16.75.105`，ELK 7.17.20）的从零学习文档：概念 → 上手 → 实操 → 配置解读 → 进阶 → 排错。
> 所有 curl 示例均已在该环境实测可复现。安装过程见 [middleware-deployment.md](middleware-deployment.md)，日常连接速查见 [middleware-usage.md](middleware-usage.md)。

**建议学习路径**：第 1 节概念 → 第 3 节打开 Kibana → 第 4 节 ES 实操 → 第 5 节日志链路 → 第 9 节接自己的服务日志 → 其余按需查阅。

---

## 1. 十分钟理解 ELK

### 1.1 四个组件各干什么

| 组件 | 角色 | 类比 |
| --- | --- | --- |
| **Elasticsearch (ES)** | 存储 + 搜索：日志最终存这里，支持全文检索与聚合 | 数据库 + 搜索引擎 |
| **Logstash** | 加工管道：接收日志 → 过滤/解析/改写 → 写入 ES | 加工厂 |
| **Filebeat** | 采集搬运：盯着日志文件，有新行就发给 Logstash | 快递员 |
| **Kibana** | 可视化界面：检索、图表、管理 ES | 浏览器里的控制台 |

### 1.2 本环境的数据流

```
服务日志文件 /opt/logs/*.log
        │  (Filebeat 逐行读取)
        ▼
   Filebeat ──beats协议:5044──▶ Logstash ──HTTP:9200──▶ Elasticsearch
                                  (过滤加工)            (索引 service-logs-<日期>)
                                                              ▲
                                              Kibana :5601 ───┘ (检索/图表)
```

### 1.3 必懂名词

- **索引 (index)**：一类数据的集合，类比数据库的"表"。本环境日志索引按天分：`service-logs-2026.11.29`。
- **文档 (document)**：一条 JSON 记录，类比"行"。一条日志就是一个文档。
- **映射 (mapping)**：字段类型定义，类比"表结构"。`text` 会分词做全文检索，`keyword` 不分词做精确匹配/聚合。
- **分片 (shard) / 副本 (replica)**：索引的物理拆分与备份。**单机开发环境副本设 0**，否则副本无处分配、集群状态 yellow。
- **近实时 (NRT)**：写入后默认 **1 秒**才可被搜索到（refresh 间隔）。写完立刻查查不到是正常现象，不是丢数据。
- **集群状态**：green 全健康 / yellow 副本未分配（单机常态，设 replicas=0 解决）/ red 有主分片丢失。

## 2. 你的环境

| 项 | 值 |
| --- | --- |
| ES | `http://172.16.75.105:9200`，账号 `elastic / abcd@123456` |
| Kibana | `http://172.16.75.105:5601/`，中文界面，UI 登录同上 |
| Logstash | beats 入口 `172.16.75.105:5044`；监控 API 仅服务器本机 `127.0.0.1:9600` |
| Filebeat | 采集服务器 `/opt/logs/*.log` |
| 日志索引 | `service-logs-<YYYY.MM.dd>`（模板已设 replicas=0） |
| 配置文件 | `/opt/elk/elasticsearch-7.17.20/config/elasticsearch.yml`、`/etc/kibana/kibana.yml`、`/etc/logstash/{logstash.yml,jvm.options,conf.d/beats.conf}`、`/etc/filebeat/filebeat.yml` |

三条命令确认环境活着（本机终端即可）：

```bash
curl -u elastic:abcd@123456 http://172.16.75.105:9200/_cluster/health?pretty   # status: green
curl -u elastic:abcd@123456 http://172.16.75.105:5601/api/status | head -c 80  # 7.17.20
curl -u elastic:abcd@123456 'http://172.16.75.105:9200/_cat/indices?v'          # 索引列表
```

> 下文 curl 省略写法约定：`ES=http://172.16.75.105:9200`、`AUTH='elastic:abcd@123456'`，即 `curl -u $AUTH $ES/...`。在服务器本机执行时把地址换成 `127.0.0.1` 亦可。

## 3. 第一步：打开 Kibana

1. 浏览器访问 `http://172.16.75.105:5601/`，用 `elastic / abcd@123456` 登录（界面已设中文）。
2. **Dev Tools**（左侧菜单 → 管理 → 开发工具）：内置 ES 命令行，本文所有 curl 都可改写成这里的形式，例如：

   ```
   GET _cluster/health
   GET _cat/indices?v
   GET service-logs-*/_search
   { "query": { "match_all": {} }, "size": 5 }
   ```

3. **建索引模式**（看日志的前提）：左侧菜单 → Management → Stack Management → 索引模式 → 创建：
   - 名称/模式：`service-logs-*`
   - 时间字段：`@timestamp`
4. **Discover**（左侧菜单 → 分析 → Discover）：选刚建的索引模式，右上角时间范围选"今天"，即可看到采集进来的日志；上方搜索框可输 KQL（见第 10 节）。

> Kibana 启动约需 1 分钟，期间访问报 "Kibana server is not ready yet" 属正常，稍等刷新。

## 4. Elasticsearch 基础实操（全部实测）

### 4.1 看集群与索引

```bash
curl -u $AUTH "$ES/_cluster/health?pretty"        # 集群健康
curl -u $AUTH "$ES/_cat/indices?v"                # 所有索引：健康/文档数/大小
curl -u $AUTH "$ES/_cat/nodes?v"                  # 节点
```

### 4.2 建索引（带映射）

```bash
curl -u $AUTH -X PUT "$ES/learn-demo" -H 'Content-Type: application/json' -d '{
  "settings": { "number_of_replicas": 0 },
  "mappings": {
    "properties": {
      "title":   { "type": "text" },
      "level":   { "type": "keyword" },
      "message": { "type": "text" },
      "ts":      { "type": "date" }
    }
  }
}'
# 期望 {"acknowledged":true,...}
```

### 4.3 增删改查文档

```bash
# 增（指定 id=1；refresh=true 让写入立即可搜，学习用，生产不要加）
curl -u $AUTH -X PUT "$ES/learn-demo/_doc/1?refresh=true" -H 'Content-Type: application/json' -d '{
  "title": "first doc", "level": "ERROR", "message": "hello elk", "ts": "2026-11-29T12:00:00"
}'
# 期望 result: created

# 查单条
curl -u $AUTH "$ES/learn-demo/_doc/1?pretty"

# 改（部分更新）
curl -u $AUTH -X POST "$ES/learn-demo/_update/1?refresh=true" -H 'Content-Type: application/json' -d '{
  "doc": { "level": "WARN" }
}'

# 删单条 / 删整个索引
curl -u $AUTH -X DELETE "$ES/learn-demo/_doc/1"
curl -u $AUTH -X DELETE "$ES/learn-demo"
```

> **新手坑**：不加 `refresh=true` 时写完立刻搜可能 0 命中——等 1 秒再搜即可（近实时特性，见 1.3）。

### 4.4 查询 DSL（由浅入深）

```bash
#  URI 简易查询
curl -u $AUTH "$ES/learn-demo/_search?q=level:ERROR&pretty"

#  match：全文检索（分词后匹配）
curl -u $AUTH "$ES/learn-demo/_search?pretty" -H 'Content-Type: application/json' -d '{
  "query": { "match": { "message": "hello" } }
}'

#  term：精确匹配（keyword 字段）
curl -u $AUTH "$ES/learn-demo/_search?pretty" -H 'Content-Type: application/json' -d '{
  "query": { "term": { "level": "ERROR" } }
}'

#  bool 组合 + 时间范围 + 排序 + 分页
curl -u $AUTH "$ES/learn-demo/_search?pretty" -H 'Content-Type: application/json' -d '{
  "query": {
    "bool": {
      "must":   [ { "match": { "message": "hello" } } ],
      "filter": [ { "term": { "level": "ERROR" } },
                  { "range": { "ts": { "gte": "2026-11-29T00:00:00" } } } ]
    }
  },
  "sort": [ { "ts": "desc" } ],
  "from": 0, "size": 10
}'

#  聚合：按 level 统计条数（keyword 才能聚合）
curl -u $AUTH "$ES/learn-demo/_search?pretty" -H 'Content-Type: application/json' -d '{
  "size": 0,
  "aggs": { "by_level": { "terms": { "field": "level" } } }
}'
```

### 4.5 批量写入 _bulk（日志场景的主力 API）

```bash
curl -u $AUTH -X POST "$ES/_bulk?refresh=true" -H 'Content-Type: application/x-ndjson' -d '
{"index":{"_index":"learn-demo","_id":"2"}}
{"level":"INFO","message":"line two"}
{"index":{"_index":"learn-demo","_id":"3"}}
{"level":"ERROR","message":"line three"}
'
```

> 格式是 NDJSON：一行动作、一行数据，**结尾必须有空行**。Logstash 写 ES 底层就是 _bulk。

## 5. 日志链路实操：一条日志的旅行

### 5.1 写入并逐段观察

```bash
# 在服务器上执行（ssh root@172.16.75.105）
echo "2026-11-29 15:00:00.000 ERROR [main] c.example.OrderService - 订单创建失败 orderId=1001" >> /opt/logs/demo.log

# 第 1 段：Filebeat 是否读到（看自身日志）
tail -5 /var/log/filebeat/filebeat-*.ndjson | grep demo.log

# 第 2 段：Logstash 是否收到（监控 API，服务器本机）
curl -s http://127.0.0.1:9600/_node/stats/pipelines?pretty | grep -A3 events

# 第 3 段：ES 是否入库（约 20 秒内）
curl -u $AUTH "$ES/_cat/indices/service-logs-*?v"
curl -u $AUTH "$ES/service-logs-*/_search?q=message:orderId&pretty" | head -40
```

### 5.2 在 Kibana 里看

Discover → 索引模式 `service-logs-*` → 时间范围"今天" → 搜索框输 `message: "orderId"`。
展开文档可看到 Filebeat 附加的字段：`host.name`、`agent.version`、`log.file.path`、`@timestamp` 等。

### 5.3 链路不通时的排查顺序

`文件有没有新行` → `filebeat 日志有没有 harvest/发送记录` → `logstash 9600 events 计数涨不涨` → `ES 索引文档数涨不涨`。哪段断了查哪段（第 12 节 FAQ）。

## 6. 配置文件解读（改配置前必读）

### 6.1 Elasticsearch `/opt/elk/elasticsearch-7.17.20/config/elasticsearch.yml`

```yaml
cluster.name: es-local          # 集群名，同集群节点必须一致
node.name: node-1               # 节点名
path.data: .../data             # 数据目录（删库跑路点，备份这里）
path.logs: .../logs             # ES 自身日志
network.host: 0.0.0.0           # 监听所有网卡（允许外部访问）
http.port: 9200                 # REST 端口
discovery.type: single-node     # 单节点模式（跳过集群发现/引导检查）
xpack.security.enabled: true    # 开启账号认证（所以 curl 要 -u）
```

堆大小在 `config/jvm.options.d/heap.options`（本环境 512m；**不超过物理内存一半**）。

### 6.2 Kibana `/etc/kibana/kibana.yml`

```yaml
server.port: 5601
server.host: "0.0.0.0"
elasticsearch.hosts: ["http://127.0.0.1:9200"]   # Kibana 去哪找 ES
elasticsearch.username: "kibana_system"          # 服务内部账号（不是 UI 登录账号！）
elasticsearch.password: "abcd@123456"
i18n.locale: "zh-CN"                             # 中文界面
```

### 6.3 Logstash `/etc/logstash/logstash.yml` + `conf.d/beats.conf`

```yaml
# logstash.yml
path.data: /var/lib/logstash
pipeline.workers: 1        # 2 核小机器设 1
http.host: 127.0.0.1       # 监控 API 只开本机
http.port: 9600
```

```ruby
# conf.d/beats.conf —— 管道三段式
input {
  beats { port => 5044 }          # 收 Filebeat
}
filter {
  # 加工区：grok / json / date / mutate（第 7 节）
}
output {
  elasticsearch {
    hosts => ["http://127.0.0.1:9200"]
    user => "elastic"
    password => "abcd@123456"
    index => "service-logs-%{+YYYY.MM.dd}"   # 按天建索引
  }
}
```

堆在 `/etc/logstash/jvm.options`（本环境 256m）。**改完管道必须 `systemctl restart logstash`**。

### 6.4 Filebeat `/etc/filebeat/filebeat.yml`

```yaml
filebeat.inputs:
  - type: filestream          # 7.x 推荐的文件输入类型
    id: service-logs          # 输入唯一 id（registry 按它记进度）
    paths:
      - /opt/logs/*.log       # 采集哪些文件（glob）
output.logstash:
  hosts: ["172.16.75.105:5044"]   # 发给 Logstash（不直连 ES）
```

Filebeat 用 **registry**（`/var/lib/filebeat/registry/`）记录每个文件读到的偏移量：重启不重采、不漏采；文件被轮转（rename）靠 inode 跟踪。

## 7. Logstash filter 进阶：把日志行解析成字段

原始日志只是一整行 `message`。用 filter 拆出时间/级别/类名，才能按字段检索与聚合。

以 Spring Boot 常见格式为例：
`2026-11-29 15:00:00.000 ERROR [main] c.example.OrderService - 订单创建失败 orderId=1001`

在 `beats.conf` 的 `filter {}` 中加：

```ruby
filter {
  grok {
    match => { "message" => "%{TIMESTAMP_ISO8601:log_time} %{LOGLEVEL:level} \[%{DATA:thread}\] %{JAVACLASS:logger} - %{GREEDYDATA:log_msg}" }
  }
  date {
    match => ["log_time", "yyyy-MM-dd HH:mm:ss.SSS"]
    target => "@timestamp"        # 用日志真实时间覆盖采集时间
  }
  mutate { remove_field => ["log_time"] }   # 清理中间字段
}
```

- **grok** 就是"带名字的正则"：`%{PATTERN:字段名}`。内置模式速查：`TIMESTAMP_ISO8601`、`LOGLEVEL`、`JAVACLASS`、`GREEDYDATA`、`IP`、`NUMBER`。调试工具：Kibana → Management → **Grok Debugger**。
- 解析失败会打 `_grokparsefailure` 标签（Discover 里搜 `tags: "_grokparsefailure"` 找漏网格式）。
- JSON 格式日志更简单：`json { source => "message" }` 一键展开。
- 改完 `systemctl restart logstash`，再写一行测试日志验证新字段。

> 学习建议：先保持透传跑通链路，再加 grok；一次只加一个 filter，便于定位问题。

## 8. Filebeat 进阶

### 8.1 Java 异常堆栈多行合并（Spring Boot 必配）

默认逐行采集会把一个异常栈拆成几十条文档。在 input 下加 `parsers`：

```yaml
filebeat.inputs:
  - type: filestream
    id: service-logs
    paths:
      - /opt/logs/*.log
    parsers:
      - multiline:
          type: pattern
          pattern: '^\d{4}-\d{2}-\d{2}'   # 以日期开头的行 = 新日志条目
          negate: true                    # 不匹配的行……
          match: after                    # ……并入上一条（堆栈行）
```

改完 `systemctl restart filebeat`。效果：一整段异常栈成为一条文档的 `message`。

### 8.2 新增采集路径 / 排除文件

```yaml
    paths:
      - /opt/logs/*.log
      - /opt/rocketmq/logs/rocketmqlogs/broker.log   # 例：采集中间件日志
    prospector.scanner.exclude_files: ['\.gz$']      # 排除轮转压缩包
```

### 8.3 常用自身运维

```bash
tail -f /var/log/filebeat/filebeat-*.ndjson     # 自身日志（ndjson 格式）
filebeat test config -c /etc/filebeat/filebeat.yml   # 配置语法检查（服务器 /opt/elk/filebeat-7.17.20/bin/ 下）
```

## 9. 把 Spring Boot 服务日志接进来

### 9.1 部署在服务器上的服务（推荐路径）

让 logback 把日志写到 `/opt/logs/<服务名>.log`，Filebeat 自动采集。`logback-spring.xml` 示例：

```xml
<configuration>
  <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
    <file>/opt/logs/order-service.log</file>
    <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
      <fileNamePattern>/opt/logs/order-service.%d{yyyy-MM-dd}.log</fileNamePattern>
      <maxHistory>7</maxHistory>
    </rollingPolicy>
    <encoder>
      <!-- 与第 7 节 grok 对应的格式 -->
      <pattern>%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level [%thread] %logger{36} - %msg%n</pattern>
      <charset>UTF-8</charset>
    </encoder>
  </appender>
  <root level="INFO">
    <appender-ref ref="FILE"/>
  </root>
</configuration>
```

> 轮转注意：用 `TimeBasedRollingPolicy`（rename 轮转）Filebeat 能靠 inode 跟踪；**不要**用 copytruncate 式轮转。

### 9.2 本机（Mac/IDE）开发的服务

日志不在服务器上，二选一：

1. **简单**：定期 `scp target/logs/app.log root@172.16.75.105:/opt/logs/`（学习阶段够用）。
2. **正规**：本机装 Filebeat（`brew install elastic/tap/filebeat-full` 或官网 tgz），配置同款 `output.logstash: ["172.16.75.105:5044"]`，input 指向本机日志目录。

### 9.3 验证

服务打一条 ERROR 日志 → Kibana Discover 搜 `message: "你的关键字"` → 展开看 `log.file.path` 确认来源文件。

## 10. Kibana 实用技巧

### 10.1 Discover 搜索（KQL 语法）

```
message: "orderId"                     # 全文关键词
message: "ERROR" and message: "timeout"  # 组合
log.file.path: "/opt/logs/demo.log"      # 按来源文件（keyword 子字段）
not message: "DEBUG"                   # 排除
```

> 加 grok 后还能：`level: "ERROR"`（精确字段过滤）、`logger: "c.example.OrderService"`。

### 10.2 做一个最小 Dashboard

1. Discover 里筛出 `message: "ERROR"` → 保存为"错误日志"搜索。
2. 左侧菜单 → 分析 → Dashboard → 新建 → 添加"错误日志"；再建一个按 `level` 的饼图（需 grok 字段或 keyword 子字段）。
3. 右上角时间范围联动所有图表。

### 10.3 索引管理与定期清理（进阶可选）

- Stack Management → 索引管理：看 `service-logs-*` 大小/文档数，可手动删除旧索引。
- 自动清理 30 天前日志（ILM，Dev Tools 执行）：

```
PUT _ilm/policy/logs-30d
{ "policy": { "phases": { "delete": { "min_age": "30d", "actions": { "delete": {} } } } } }

PUT _index_template/service-logs
{ "index_patterns": ["service-logs-*"],
  "template": { "settings": { "number_of_replicas": 0, "index.lifecycle.name": "logs-30d" } } }
```

> 模板更新只影响**之后新建**的索引；已有索引需单独 `PUT service-logs-*/_settings {"index.lifecycle.name":"logs-30d"}`。

## 11. 运维速查

| 操作 | 命令（服务器上） |
| --- | --- |
| 启停四件 | `systemctl restart elasticsearch kibana logstash filebeat` |
| 看状态 | `systemctl status <名>` / `journalctl -u <名> -n 50` |
| ES 自身日志 | `/opt/elk/elasticsearch-7.17.20/logs/es-local.log`、`/var/log/elasticsearch/gc.log` |
| Kibana 日志 | `/var/log/kibana/kibana.log` |
| Logstash 日志 | `/var/log/logstash/logstash-plain.log` |
| Filebeat 日志 | `/var/log/filebeat/filebeat-*.ndjson` |
| 内存 | `free -h`（常驻集 available ≈ 1.2G；启 RocketMQ 前先停 Kibana/Logstash 之一） |
| 全链路自检 | `bash /opt/packages/mw-elk.sh verify` |

**改配置生效方式**：ES/Kibana/Logstash/Filebeat 均为重启生效（`systemctl restart <名>`）；ES 的 `_settings`/模板类 API 是在线生效。

## 12. FAQ（新手高频问题）

| 现象 | 原因与解决 |
| --- | --- |
| 集群 yellow | 单节点副本未分配。索引设 `number_of_replicas: 0`（本环境模板已设；手动建的索引记得带） |
| 写完立刻搜不到 | 近实时 1s refresh。等 1 秒或加 `?refresh=true`（仅学习用） |
| Kibana "server is not ready yet" | 启动中（约 1 分钟）；久不好查 `/var/log/kibana/kibana.log`，常见为 ES 连不上/账号错 |
| 服务器重启后 Kibana `failed`，日志 `ENOENT .../kibana.pid` | `/var/run` 重启清空。本环境 unit 已加 `RuntimeDirectory=kibana` 修复；若复现：`systemctl reset-failed kibana && systemctl start kibana` |
| Kibana 登录报账号错 | UI 登录用 ES 用户（elastic）；`kibana_system` 只供服务内部连 ES，不能登 UI |
| 日志写了但 ES 没有 | 按 5.3 顺序逐段查：文件路径是否匹配 `/opt/logs/*.log` → filebeat 日志 → logstash events → ES 索引 |
| Logstash 报 ES 401 | `beats.conf` output 的 user/password 与 ES 实际不符 |
| 异常栈被拆成几十条 | 配多行合并（8.1） |
| 服务器 OOM / 服务被杀 | 3.8G 内存红线：别同时常驻 RocketMQ 三服务；`free -h` 先看余量 |
| curl 报 connection refused | 服务没起或监听地址不对：`ss -tlnp \| grep 端口` 确认 |
| 中文日志乱码 | logback encoder 加 `<charset>UTF-8</charset>`；终端 locale 用 UTF-8 |

## 13. 学习路径与参考

1. **第 1 周**：本文 1~5 节 + 每天在 Discover 看自己的服务日志；ES 官方入门（<https://www.elastic.co/guide/en/elasticsearch/reference/7.17/getting-started.html>）。
2. **第 2 周**：第 7~9 节，给日志加 grok 字段、做第一个 Dashboard；Kibana Grok Debugger 练正则。
3. **进阶**：Query DSL 全解（bool/agg）、ILM 生命周期、Filebeat modules（nginx/mysql 现成解析）、ES 集群原理（分片/副本/脑裂）。
4. 官方文档统一入口（选 7.17 版本）：<https://www.elastic.co/guide/index.html>。

> 环境账号为本地开发凭据；生产凭据由部署平台密钥管理，不写入仓库（AGENTS.md 约定）。