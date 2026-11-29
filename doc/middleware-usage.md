# 中间件使用文档

> 面向新人：本项目各模块依赖的中间件**连哪里、用什么账号、怎么配置、怎么验证**。
> 服务器安装过程见 [middleware-deployment.md](middleware-deployment.md)；模块级上手步骤见各模块自己的 `README.md`。

## 一、总览

开发中间件集中在虚拟机 `172.16.75.105`（Debian 12 aarch64，2 核 / 3.8G）。
MongoDB / ES / RocketMQ 另有历史实例（`.117 / .110 / .106`），**项目配置当前仍连历史实例**，`.105` 为备用实例，切换方法见各节。

| 中间件 | 版本 | 项目当前连接 | .105 备用实例 | 账号 / 密码 | 使用模块 |
| --- | --- | --- | --- | --- | --- |
| MySQL | 8.x | `172.16.75.105:3306` | 同左（主实例） | `root / abcd@123456` | 绝大多数业务模块 |
| Redis | 6/7/8 多版本 | `172.16.75.105:6379` | 同左（主实例） | 密码 `abcd@123456` | redis-lettuce、redisson、oauth、portal、gateway、dynamic-jpa 等 |
| Nacos | 3.x | `172.16.75.105:8848` | 同左（主实例） | `nacos / nacos` | oauth-auth、portal、gateway |
| MinIO | RELEASE.2025-10-15 | `172.16.75.105:9000` | 同左（主实例） | `root / 12345678` | springboot-minio、mino-springboot-starter |
| MongoDB | 7.0.14 | `172.16.75.117:27017` | `172.16.75.105:27017`（常驻） | `mongo-test / 123456`（认证库 `mongo-test`） | springboot-mongodb |
| Elasticsearch | 7.17.20 | `172.16.75.110:9200` | `172.16.75.105:9200`（常驻） | `elastic / abcd@123456` | springboot-elasticsearch、elasticsearch-starter |
| Kibana | 7.17.20 | — | `http://172.16.75.105:5601/`（常驻） | UI 登录 `elastic / abcd@123456` | 日志 / 索引可视化 |
| Logstash | 7.17.20 | — | `172.16.75.105:5044`（beats 入口，常驻） | 管道用 `elastic / abcd@123456` 写 ES | 日志管道 |
| Filebeat | 7.17.20 | — | 采集 `/opt/logs/*.log` → Logstash（常驻） | 无 | 服务日志采集 |
| RocketMQ | 4.9.6 | `172.16.75.106:9876` | `172.16.75.105:9876`（**默认停止**） | 无 ACL | springboot-rocketmq、ddd 各服务 |

**常驻策略**：MySQL / Redis / Nacos / MinIO / MongoDB / ES / Kibana / Logstash / Filebeat 常驻；RocketMQ 三服务因内存不足默认停止，用前启动（见「服务管理速查」）。

## 二、MySQL

### 连接配置（字面量，禁 `${...}` 占位符）

```yaml
spring:
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://172.16.75.105:3306/redis_lettuce?characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: abcd@123456
```

- 库不存在时可在 url 追加 `createDatabaseIfNotExist=true` 自动建库（oauth、rocketmq 模块用法）。
- 各模块使用独立库：`oauth_auth`、`portal`、`springboot-jpa`、`springboot-rocketmq`、`redis_lettuce` 等，见模块 README。

### 命令行验证

```bash
mysql -h 172.16.75.105 -P 3306 -uroot -p'abcd@123456' -e 'SHOW DATABASES;'
```

## 三、Redis

### 连接配置

```yaml
spring:
  data:
    redis:
      host: 172.16.75.105
      port: 6379
      database: 1          # 各模块约定不同：oauth/portal/gateway 用 0，redis-lettuce/dynamic-jpa 用 1
      password: abcd@123456
      timeout: 3000ms
```

### 命令行验证

```bash
redis-cli -h 172.16.75.105 -p 6379 -a 'abcd@123456' ping     # 期望 PONG
```

- 服务器装有 redis-6 / redis-7 / redis-8 多版本（`/opt/redis/`），当前监听 6379 的实例为开发统一入口。
- OAuth 双 Token 键格式：`oauth:access:{userId}:{jti}` / `oauth:refresh:{userId}:{jti}`（下游 starter 吊销校验依赖）。

## 四、Nacos 3.x

### 连接配置（oauth-auth / portal / gateway 三模块）

```yaml
spring:
  config:
    import:
      - nacos:portal-service.yml
      - nacos:portal-service-dev.yml
  cloud:
    nacos:
      config:
        server-addr: 172.16.75.105:8848
        namespace: 843357a7-a777-432e-8177-4cd4b695b5fb   # springboot-jdk21 命名空间
        group: DEFAULT_GROUP
        username: nacos
        password: nacos
        refresh-enabled: true
      discovery:
        server-addr: 172.16.75.105:8848
        namespace: 843357a7-a777-432e-8177-4cd4b695b5fb
        group: DEFAULT_GROUP
        username: nacos
        password: nacos
```

- 管理平台：`http://172.16.75.105:8080/`（`nacos / nacos`）；gRPC 端口 `9848`（客户端自动 +1000，无需配置）。
- 业务配置（数据源、Redis 凭据等）在命名空间内的 `*-dev.yml` data-id 中维护，本地 yml 只留引导参数——这是项目唯一允许的 `spring.config.import` 例外（见 AGENTS.md）。
- **Nacos 3.x 已移除 v1 API**（返回 501）。查实例用管理平台或：

```bash
curl 'http://172.16.75.105:8848/nacos/v3/admin/ns/instance/list?serviceName=portal-service'
```

## 五、MinIO

### 连接配置

```yaml
minio:
  url: http://172.16.75.105:9000
  accessKey: root
  secretKey: 12345678
  bucketName: default-buckets
```

### 验证与常用操作

```bash
# 健康检查（免认证）
curl http://172.16.75.105:9000/minio/health/live        # 期望 200

# Python S3 客户端验证账号
python3 -c "import boto3; c=boto3.client('s3',endpoint_url='http://172.16.75.105:9000',aws_access_key_id='root',aws_secret_access_key='12345678'); print(c.list_buckets())"
```

- 默认桶 `default-buckets` 不存在时先创建（模块接口或 mc：`mc mb local/default-buckets`）。
- 服务器端为**源码编译安装**（社区版官方已停发二进制），systemd 服务名 `minio`，数据目录 `/opt/minio/data`。
- 新版社区版已移除 Web 控制台，管理用 mc 客户端或 S3 API。

## 六、MongoDB

### 连接配置（springboot-mongodb 模块现状）

```yaml
spring:
  data:
    mongodb:
      host: 172.16.75.117        # 切换 .105 备用实例时改为 172.16.75.105
      port: 27017
      authentication-database: mongo-test
      database: mongo-test
      username: mongo-test
      password: "123456"
      auto-index-creation: false
```

### 验证与常用操作

```bash
# mongosh（.105 服务器 /opt/mongodb/mongosh-*/bin/mongosh，或本机安装）
mongosh 'mongodb://mongo-test:123456@172.16.75.105:27017/mongo-test?authSource=mongo-test' --eval 'db.runCommand({ping:1})'

# 无 mongosh 时用 pymongo
python3 -c "from pymongo import MongoClient; c=MongoClient('mongodb://mongo-test:123456@172.16.75.105:27017/mongo-test?authSource=mongo-test'); print(c['mongo-test'].command('ping'))"
```

- 无需建表；模块 `/test/createCollection` 接口可创建集合。
- `.105` 实例 WiredTiger 缓存限制 0.3G（小内存适配），账号权限 `readWrite + userAdmin`（限 mongo-test 库）。

## 七、Elasticsearch 7.17.20

### 连接配置（springboot-elasticsearch 模块现状）

```yaml
spring:
  elasticsearch:
    uris: http://172.16.75.110:9200   # 切换 .105 备用实例时改为 http://172.16.75.105:9200
    username: elastic
    password: abcd@123456
    connection-timeout: 10
  data:
    elasticsearch:
      repositories:
        enabled: true
```

### 验证与常用操作

```bash
curl -u elastic:abcd@123456 http://172.16.75.105:9200/                  # 版本信息
curl -u elastic:abcd@123456 http://172.16.75.105:9200/_cluster/health   # 期望 green
curl -u elastic:abcd@123456 http://172.16.75.105:9200/_cat/indices?v    # 索引列表
```

- `.105` 实例为单节点（`discovery.type: single-node`），堆 512m，xpack security 开启。
- 客户端兼容：Boot 3.5 的 spring-data-elasticsearch 5.x 连 7.17 服务端需走 RestHighLevelClient 兼容模式或 RestClient 直连（模块现有用法见模块 README）。

## 八、RocketMQ 4.9.6

### 连接配置（springboot-rocketmq 模块现状）

```yaml
rocketmq:
  name-server: 172.16.75.106:9876   # 切换 .105 备用实例时改为 172.16.75.105:9876
  producer:
    group: xxx-producer-group      # 必填，事务消息复用该组
```

- 客户端 `rocketmq-client 5.3.0`（starter 传递）走 remoting 协议，**向下兼容 4.9.x broker**，不要误升 5.x broker。
- `.105` 备用实例**默认停止**，用前在服务器执行：

```bash
systemctl start rocketmq-nameserver rocketmq-broker rocketmq-dashboard
# 用完释放内存
systemctl stop rocketmq-dashboard rocketmq-broker rocketmq-nameserver
```

### 验证与常用操作

```bash
# Dashboard：.106 主实例 http://172.16.75.106:8080/ ；.105 备用 http://172.16.75.105:8180/
# 服务器命令行（/opt/rocketmq/bin，JAVA_HOME=/opt/jdk/jdk1.8.0_471）
sh /opt/rocketmq/bin/mqadmin clusterList -n 127.0.0.1:9876
sh /opt/rocketmq/bin/mqadmin topicList -n 127.0.0.1:9876
```

- `.105` broker 已设 `brokerIP1=172.16.75.105`（跨机访问必须，否则注册内网回环地址）、`autoCreateTopicEnable=true`。
- 端到端示例：`springboot-rocketmq` 模块 README 的 8 种发送方式 + 事务回查 + 本地消息表。

## 九、Kibana 7.17.20

- 地址：`http://172.16.75.105:5601/`，**中文界面**（`i18n.locale: zh-CN`）。
- UI 登录：`elastic / abcd@123456`（ES 用户）；Kibana 服务自身连 ES 用内置 `kibana_system` 账号（密码同 `abcd@123456`，已在 `/etc/kibana/kibana.yml` 配好，勿改 UI 登录用途）。
- 看日志：菜单 **Management → Stack Management → Index Patterns** 创建 `service-logs-*`（时间字段选 `@timestamp`），再到 **Discover** 检索；或直接 **Dev Tools** 执行 ES API。

```bash
curl -u elastic:abcd@123456 http://172.16.75.105:5601/api/status | head -c 120   # 版本与状态
```

## 十、Logstash 7.17.20

- 管道：`/etc/logstash/conf.d/beats.conf` —— input beats `5044` → filter（当前透传，按需加 grok/json）→ output ES 索引 `service-logs-%{+YYYY.MM.dd}`。
- 堆 256m（`/etc/logstash/jvm.options`），JDK17；监控 API `http://127.0.0.1:9600/_node/stats`（仅本机）。
- 改管道后 `systemctl restart logstash`；单节点 ES 已建索引模板 `service-logs`（replicas=0，避免 yellow）。

```bash
curl -s http://127.0.0.1:9600/_node/pipelines?pretty | head -20    # 服务器上看管道状态
```

## 十一、Filebeat 7.17.20

- 采集约定：**各服务日志落到服务器 `/opt/logs/*.log`** 即自动采集（`/etc/filebeat/filebeat.yml` 的 filestream input）；新增路径改该文件后 `systemctl restart filebeat`。
- 输出到 Logstash `172.16.75.105:5044`（不直连 ES）；自身日志 `/var/log/filebeat/`。
- 本机开发服务（Mac/IDE 启动）日志不在服务器上：要么 scp/挂载到 `/opt/logs/`，要么在本机另跑 filebeat 指向同一 Logstash。

```bash
# 全链路自测：写一行日志 → 20s 内 ES 可检索
echo "hello-$(date +%s)" >> /opt/logs/demo.log
curl -u elastic:abcd@123456 'http://172.16.75.105:9200/service-logs-*/_search?q=message:hello-*&size=1'
```

## 十二、服务管理速查（172.16.75.105）

| 服务 | systemd 名 | 端口 | 开机自启 | 数据 / 日志 |
| --- | --- | --- | --- | --- |
| MySQL | `mysql` | 3306 | 是 | `/opt/mysql8/mysql` |
| Redis | 见 `ss -tlnp \| grep 6379` | 6379 | 是 | `/opt/redis/` |
| Nacos | 见 `ps -ef \| grep nacos` | 8848 / 9848 / 8080 | 是 | `/opt/nacos/{data,logs}` |
| MinIO | `minio` | 9000 | 是 | `/opt/minio/data`；`journalctl -u minio` |
| MongoDB | `mongod` | 27017 | 是 | `/opt/mongodb/{data,logs}` |
| Elasticsearch | `elasticsearch` | 9200 | 是 | `/opt/elk/elasticsearch-7.17.20/{data,logs}`、`/var/log/elasticsearch/gc.log` |
| Kibana | `kibana` | 5601 | 是 | `/etc/kibana/kibana.yml`；`/var/log/kibana/kibana.log` |
| Logstash | `logstash` | 5044 / 9600 | 是 | `/etc/logstash/conf.d/`；`/var/log/logstash/` |
| Filebeat | `filebeat` | — | 是 | `/etc/filebeat/filebeat.yml`；`/var/log/filebeat/` |
| RocketMQ NameServer | `rocketmq-nameserver` | 9876 | **否** | `/opt/rocketmq/logs` |
| RocketMQ Broker | `rocketmq-broker` | 10911 | **否** | `/opt/rocketmq/store` |
| RocketMQ Dashboard | `rocketmq-dashboard` | 8180 | **否** | `journalctl -u rocketmq-dashboard` |

```bash
systemctl status <服务名>          # 状态
journalctl -u <服务名> -n 50       # 最近日志
free -h                            # 内存（全部常驻后关注 available）
```

## 十三、注意事项

1. **配置一律字面量**：禁止 `${...}` 占位符与外置 `config/application-local.yml`（AGENTS.md 约定）；Nacos 三模块除外（引导参数 + config.import）。
2. **内存红线**：3.8G 机器不要同时常驻 RocketMQ 三服务 + ES + 其余全部；启动 RocketMQ 前先看 `free -h`。
3. **DNS 间歇故障**：服务器 DNS `172.16.75.2` 偶发解析失败，关键镜像域名已固化 `/etc/hosts`；应用连接用 IP 不受影响。
4. **凭据边界**：本文档账号为本地开发环境凭据；生产凭据由部署平台密钥管理，不写入仓库。