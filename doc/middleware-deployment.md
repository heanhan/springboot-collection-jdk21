# 中间件部署文档（172.16.75.105）

> 面向新人：从零在开发虚拟机上安装 / 重装本项目全部中间件的可复现步骤。
> 连接与使用见 [middleware-usage.md](middleware-usage.md)。
> 服务器已留有可复现安装脚本 `/opt/packages/mw-install.sh`（子命令 `minio|mongo|rocketmq|es`），本文与其一致。
> 既有的 Redis / Nacos 由 `/opt/packages/mw-existing.sh` 转 systemd 托管（见第八章）。

## 一、环境概览

| 项 | 值 |
| --- | --- |
| 主机 | `172.16.75.105`（SSH 22，凭据向管理员索取，不写入仓库） |
| 系统 | Debian 12 bookworm，**aarch64（ARM64）**——所有包必须选 arm64/aarch64 |
| 资源 | 2 核 / 3.8G 内存 / 系统盘约 19G（决定 JVM 与常驻策略） |
| 部署根 | `/opt/`，systemd 管理 |
| JDK | `/opt/jdk/jdk1.8.0_471`（RocketMQ）、`/opt/jdk/jdk-17.0.12`（Nacos / ES）、`/opt/jdk/jdk-25.0.1` |
| Go | `/opt/go`（1.25.5，MinIO 编译用） |
| 安装包 | `/opt/packages/`（含下载脚本与安装脚本，保留供离线重装） |

目录布局：

```
/opt/
├── mysql8/mysql          # MySQL 8（既有）
├── redis/redis-{6,7,8}   # Redis 多版本（既有；redis-6 在用 6379，systemd: redis）
├── nacos/                # Nacos 3.x（既有，systemd: nacos）
├── minio/                # MinIO 二进制 + data/（源码编译产物）
├── minio-src/            # MinIO 源码（编译用）
├── mongodb/              # MongoDB 7.0.14 + mongosh + data/ logs/ mongod.conf
├── rocketmq/             # RocketMQ 4.9.6 + dashboard.jar + store/
├── elk/elasticsearch-7.17.20/   # ES（rpm 解包）
├── elk/kibana-7.17.20/          # Kibana（配置 /etc/kibana）
├── elk/logstash-7.17.20/        # Logstash（配置 /etc/logstash）
├── elk/filebeat-7.17.20/        # Filebeat（配置 /etc/filebeat）
├── go/                   # Go 工具链
├── apache-maven-3.9.9/   # Maven（Dashboard 构建用）
└── packages/             # 安装包 + mw-install.sh + 各安装日志
```

## 二、前置准备

### 2.1 下载源（实测可用，2026-11）

| 包 | 首选源 | 说明 |
| --- | --- | --- |
| RocketMQ 4.9.6 bin zip | `https://mirrors.huaweicloud.com/apache/rocketmq/4.9.6/rocketmq-all-4.9.6-bin-release.zip` | archive.apache.org 仅 ~45KB/s，华为云满速 |
| RocketMQ Dashboard 1.0.0 源码 | `https://mirrors.huaweicloud.com/apache/rocketmq/rocketmq-dashboard/1.0.0/rocketmq-dashboard-1.0.0-source-release.zip` | 官方无预编译 jar，需 Maven 构建 |
| Maven 3.9.9 bin zip | `https://mirrors.huaweicloud.com/apache/maven/maven-3/3.9.9/binaries/apache-maven-3.9.9-bin.zip` | 构建 Dashboard 用 |
| MongoDB 7.0.14 | `https://fastdl.mongodb.org/linux/mongodb-linux-aarch64-ubuntu2204-7.0.14.tgz` | **官方无 debian12-arm64 包**（403）；ubuntu2204 arm64 包 glibc 兼容 Debian 12 |
| Elasticsearch 7.17.20 | `https://mirrors.tuna.tsinghua.edu.cn/elasticstack/7.x/yum/7.17.20/elasticsearch-7.17.20-aarch64.rpm` | 清华 yum 镜像 ~8MB/s；官方 tar 慢且不稳。rpm 用 `rpm2cpio \| cpio` 解包 |
| Kibana / Logstash / Filebeat 7.17.20 | 同上目录的 `kibana-7.17.20-aarch64.rpm` / `logstash-7.17.20-aarch64.rpm` / `filebeat-7.17.20-aarch64.rpm` | 与 ES 版本严格对齐；安装脚本 `/opt/packages/mw-elk.sh` |
| Go 1.25.5 | `https://golang.google.cn/dl/go1.25.5.linux-arm64.tar.gz` | 中国官方镜像 |
| MinIO 源码 | `https://github.com/minio/minio/archive/refs/tags/RELEASE.2025-10-15T17-29-55Z.zip` | **社区版官方已停发二进制**（dl.min.io 410），只能源码编译；GitHub 慢时用 `https://gh-proxy.com/<原URL>` 加速，**下载后必须与官方包 sha256 比对** |
| mongosh（可选） | `https://github.com/mongodb-js/mongosh/releases/download/v2.14.3/mongosh-2.14.3-linux-arm64-openssl3.tgz` | Debian 12 选 openssl3；非必需（建账号可用 pymongo） |

### 2.2 系统准备

```bash
# 解包工具（ES rpm 用）
apt-get install -y rpm2cpio cpio

# DNS 间歇故障规避：172.16.75.2（VMware NAT DNS）偶发 no such host，
# 解析成功时把关键域名固化到 /etc/hosts（IP 以当次 getent 结果为准）
getent hosts mirrors.aliyun.com goproxy.io
echo '<IP> mirrors.aliyun.com' >> /etc/hosts
echo '<IP> goproxy.io' >> /etc/hosts

# ES 内核参数
echo 'vm.max_map_count=262144' > /etc/sysctl.d/99-elasticsearch.conf
sysctl -w vm.max_map_count=262144
```

## 三、MinIO（源码编译）

```bash
# 1. Go 工具链
tar -C /opt -xzf /opt/packages/go.tar.gz
export PATH=/opt/go/bin:$PATH GOPROXY=https://mirrors.aliyun.com/goproxy/,https://goproxy.io,direct
# 注意：goproxy.cn 在本机 DNS 曾解析失败，故首选阿里云 goproxy

# 2. 源码（代理包须与官方包哈希一致后再用）
cd /opt && unzip -q /opt/packages/minio-src.zip
mv minio-RELEASE.2025-10-15T17-29-55Z minio-src
sha256sum /opt/packages/minio-src.zip /opt/packages/minio-src-proxy.zip   # 两行必须相同

# 3. 编译（2 核约数分钟；ldflags 注入版本号，否则显示 DEVELOPMENT.GOGET）
mkdir -p /opt/minio/data && cd /opt/minio-src
go build -trimpath \
  -ldflags "-X github.com/minio/minio/cmd.Version=RELEASE.2025-10-15T17-29-55Z -X github.com/minio/minio/cmd.ReleaseTag=RELEASE.2025-10-15T17-29-55Z" \
  -o /opt/minio/minio .
```

systemd（`/etc/systemd/system/minio.service`）：

```ini
[Unit]
Description=MinIO Object Storage
After=network.target

[Service]
Environment=MINIO_ROOT_USER=root
Environment=MINIO_ROOT_PASSWORD=12345678
ExecStart=/opt/minio/minio server /opt/minio/data --address :9000
Restart=on-failure
LimitNOFILE=65535

[Install]
WantedBy=multi-user.target
```

> 新版社区版已移除 Web 控制台：若 `minio server --help` 无 `console-address` 选项，不要加 `--console-address :9001`。

```bash
systemctl daemon-reload && systemctl enable --now minio
curl http://127.0.0.1:9000/minio/health/live    # 200
```

## 四、MongoDB 7.0.14

```bash
tar -C /opt -xzf /opt/packages/mongodb.tgz
mv /opt/mongodb-linux-aarch64-ubuntu2204-7.0.14 /opt/mongodb
mkdir -p /opt/mongodb/data /opt/mongodb/logs
# 可选运维 shell
tar -C /opt/mongodb -xzf /opt/packages/mongosh.tgz
```

`/opt/mongodb/mongod.conf`（**先不含 security，建完账号再追加**）：

```yaml
storage:
  dbPath: /opt/mongodb/data
  wiredTiger:
    engineConfig:
      cacheSizeGB: 0.3        # 小内存适配，默认会吃 (RAM-1G)/2
systemLog:
  destination: file
  path: /opt/mongodb/logs/mongod.log
  logAppend: true
net:
  port: 27017
  bindIp: 0.0.0.0
processManagement:
  fork: true
  pidFilePath: /opt/mongodb/mongod.pid
```

建业务账号（localhost exception，无需 mongosh）：

```bash
/opt/mongodb/bin/mongod -f /opt/mongodb/mongod.conf
pip3 install --break-system-packages -i https://mirrors.aliyun.com/pypi/simple/ pymongo
python3 - <<'EOF'
from pymongo import MongoClient
c = MongoClient('mongodb://127.0.0.1:27017/', serverSelectionTimeoutMS=10000)
c['mongo-test'].command('createUser', 'mongo-test', pwd='123456',
    roles=[{'role':'readWrite','db':'mongo-test'},{'role':'userAdmin','db':'mongo-test'}])
EOF
# 开启认证并转 systemd
printf 'security:\n  authorization: enabled\n' >> /opt/mongodb/mongod.conf
/opt/mongodb/bin/mongod -f /opt/mongodb/mongod.conf --shutdown
```

systemd（`mongod.service`）：`Type=forking`、`PIDFile=/opt/mongodb/mongod.pid`、`ExecStart=/opt/mongodb/bin/mongod -f /opt/mongodb/mongod.conf`、`ExecStop=... --shutdown`，然后 `enable --now`。

验证：`pymongo` 带 `authSource=mongo-test` 连接 ping 返回 `{'ok': 1.0}`。

## 五、RocketMQ 4.9.6 + Dashboard

```bash
cd /opt && unzip -q /opt/packages/rocketmq.zip
mv rocketmq-all-4.9.6-bin-release rocketmq
```

**JVM 调小（必做，默认 4g/8g 堆 + AlwaysPreTouch 在 3.8G 机器直接崩溃）**：

```bash
sed -i 's/-Xms4g -Xmx4g -Xmn2g/-Xms256m -Xmx256m -Xmn128m/' /opt/rocketmq/bin/runserver.sh
sed -i 's/-server -Xms8g -Xmx8g/-server -Xms512m -Xmx512m/' /opt/rocketmq/bin/runbroker.sh
sed -i 's/MaxDirectMemorySize=15g/MaxDirectMemorySize=1g/' /opt/rocketmq/bin/runbroker.sh
# JDK8 ARM 版 G1 是实验特性，不解锁报 "VM option 'UseG1GC' is experimental"
sed -i 's/-XX:+UseG1GC/-XX:+UnlockExperimentalVMOptions -XX:+UseG1GC/' /opt/rocketmq/bin/runbroker.sh
```

> 注意 4.9.6 的 runbroker.sh 堆参数行是 `-server -Xms8g -Xmx8g`（**没有** `-Xmn4g` 同行），sed 模式写错会静默不生效。

`/opt/rocketmq/conf/broker.conf`：

```properties
brokerClusterName = DefaultCluster
brokerName = broker-a
brokerId = 0
brokerRole = ASYNC_MASTER
flushDiskType = ASYNC_FLUSH
brokerIP1 = 172.16.75.105
listenPort = 10911
namesrvAddr = 127.0.0.1:9876
autoCreateTopicEnable = true
storePathRootDir = /opt/rocketmq/store
```

systemd 两个服务（均 `Environment=JAVA_HOME=/opt/jdk/jdk1.8.0_471`）：
- `rocketmq-nameserver.service`：`ExecStart=/opt/rocketmq/bin/mqnamesrv`，`ExecStop=/opt/rocketmq/bin/mqshutdown namesrv`
- `rocketmq-broker.service`：`After/Requires=rocketmq-nameserver`，`ExecStart=/opt/rocketmq/bin/mqbroker -c /opt/rocketmq/conf/broker.conf`

Dashboard 构建（官方无预编译 jar）：

```bash
unzip -q /opt/packages/maven.zip -d /opt
unzip -q /opt/packages/dashboard-src.zip -d /opt
# 阿里云镜像加速依赖（写入 /opt/apache-maven-3.9.9/conf/settings.xml 的 <mirrors>）
#   <mirror><id>aliyun</id><mirrorOf>central</mirrorOf><url>https://maven.aliyun.com/repository/public</url></mirror>
cd /opt/rocketmq-dashboard-1.0.0
JAVA_HOME=/opt/jdk/jdk1.8.0_471 /opt/apache-maven-3.9.9/bin/mvn -B package -DskipTests
cp target/rocketmq-dashboard-1.0.0.jar /opt/rocketmq/dashboard.jar
```

`rocketmq-dashboard.service`：`ExecStart=/opt/jdk/jdk1.8.0_471/bin/java -Xms128m -Xmx256m -jar /opt/rocketmq/dashboard.jar --server.port=8180 --rocketmq.config.namesrvAddr=127.0.0.1:9876`。
**端口 8180**：避开 Nacos 3.x 管理平台占用的 8080。

**常驻策略：三服务 `systemctl disable --now`（默认停止）**，需要时再 start（见使用文档）。

## 六、Elasticsearch 7.17.20

```bash
useradd -m elasticsearch                      # ES 禁止 root 运行
# rpm 解包（清华镜像）
mkdir -p /opt/elk/es-rpm && cd /opt/elk/es-rpm
rpm2cpio /opt/packages/elasticsearch.rpm | cpio -idm --quiet
mv usr/share/elasticsearch /opt/elk/elasticsearch-7.17.20
cp -rn etc/elasticsearch/. /opt/elk/elasticsearch-7.17.20/config/
```

**rpm 布局三个必做适配**（tar 包没有这些问题）：

```bash
# 1) bin/elasticsearch-env 会 source /etc/sysconfig/elasticsearch 且要求 ES_PATH_CONF
cat > /etc/sysconfig/elasticsearch <<'EOF'
ES_PATH_CONF=/opt/elk/elasticsearch-7.17.20/config
ES_JAVA_HOME=/opt/jdk/jdk-17.0.12
EOF
# 2) rpm 版 jvm.options 的 gc.log / heapdump 指向 rpm 标准路径
mkdir -p /var/log/elasticsearch /var/lib/elasticsearch
chown elasticsearch:elasticsearch /var/log/elasticsearch /var/lib/elasticsearch
# 3) bundled JDK21 在本机 ARM 内核崩溃（registerNatives），改用 JDK17（上面 ES_JAVA_HOME）
```

`config/elasticsearch.yml`：

```yaml
cluster.name: es-local
node.name: node-1
path.data: /opt/elk/elasticsearch-7.17.20/data
path.logs: /opt/elk/elasticsearch-7.17.20/logs
network.host: 0.0.0.0
http.port: 9200
discovery.type: single-node
xpack.security.enabled: true
```

堆与权限、密码：

```bash
printf -- '-Xms512m\n-Xmx512m\n' > /opt/elk/elasticsearch-7.17.20/config/jvm.options.d/heap.options
chown -R elasticsearch:elasticsearch /opt/elk
# bootstrap 密码（首启生效），启动后经 API 固化
sudo -u elasticsearch bash -c 'export ES_JAVA_HOME=/opt/jdk/jdk-17.0.12; echo "abcd@123456" | /opt/elk/elasticsearch-7.17.20/bin/elasticsearch-keystore add -f -x bootstrap.password'
```

systemd（`elasticsearch.service`）：`User/Group=elasticsearch`、`Environment=ES_JAVA_HOME=/opt/jdk/jdk-17.0.12`、`ExecStart=/opt/elk/elasticsearch-7.17.20/bin/elasticsearch`（前台进程，Type=simple）、`LimitNOFILE=65535`、`LimitMEMLOCK=infinity`、`TimeoutStartSec=180`。

启动后固化 elastic 密码：

```bash
systemctl enable --now elasticsearch
curl -u elastic:abcd@123456 -X POST http://127.0.0.1:9200/_security/user/elastic/_password \
  -H 'Content-Type: application/json' -d '{"password":"abcd@123456"}'
curl -u elastic:abcd@123456 http://127.0.0.1:9200/_cluster/health   # green
```

## 七、ELK 扩展：Kibana / Logstash / Filebeat

> 一键脚本：`bash /opt/packages/mw-elk.sh {download|kibana|logstash|filebeat|verify}`。
> 与 ES 不同：这三件配置**走 rpm 标准路径 `/etc/<name>`**（wrapper 脚本默认读这里），程序体在 `/opt/elk/<name>-7.17.20`，数据/日志在 `/var/lib/<name>`、`/var/log/<name>`。

### 7.1 Kibana（5601）

```bash
# rpm 解包同 ES；运行用户 kibana（非 root）
useradd -m kibana
```

`/etc/kibana/kibana.yml` 关键项：

```yaml
server.port: 5601
server.host: "0.0.0.0"
elasticsearch.hosts: ["http://127.0.0.1:9200"]
elasticsearch.username: "kibana_system"     # 服务账号，非 UI 登录账号
elasticsearch.password: "abcd@123456"
i18n.locale: "zh-CN"
pid.file: /var/run/kibana/kibana.pid
logging.dest: /var/log/kibana/kibana.log
```

- 先经 ES API 设 `kibana_system` 密码：`POST /_security/user/kibana_system/_password`（用 elastic 认证）。
- systemd：`User=kibana`，`ExecStart=/opt/elk/kibana-7.17.20/bin/kibana`，`TimeoutStartSec=180`（启动约 1 分钟）；**必须** `RuntimeDirectory=kibana`（`/var/run` 为 tmpfs，重启后目录消失，pid.file 写入失败会 FATAL），并设 `StartLimitIntervalSec=0` + `RestartSec=10`（避免开机 ES 未就绪时反复重启触发 "repeated too quickly"）。ES/Logstash/Filebeat unit 同样加了后两项。
- UI 登录用 ES 用户（elastic / abcd@123456）。

### 7.2 Logstash（5044 beats → ES）

- 堆调小：`sed -i 's/^-Xms1g/-Xms256m/; s/^-Xmx1g/-Xmx256m/' /etc/logstash/jvm.options`。
- JDK：`/etc/sysconfig/logstash` 与 systemd 均设 `LS_JAVA_HOME=/opt/jdk/jdk-17.0.12`（bundled JDK 同 ES 有 ARM 崩溃风险）。
- `/etc/logstash/logstash.yml`：`path.data: /var/lib/logstash`、`pipeline.workers: 1`、监控 `http.host: 127.0.0.1` / `http.port: 9600`。
- 管道 `/etc/logstash/conf.d/beats.conf`：`input { beats { port => 5044 } }` → `output { elasticsearch { hosts => ["http://127.0.0.1:9200"] user => "elastic" password => "abcd@123456" index => "service-logs-%{+YYYY.MM.dd}" } }`。
- 单节点适配：建索引模板 `PUT /_index_template/service-logs`（`index_patterns: ["service-logs-*"]`、`number_of_replicas: 0`），否则副本未分配 yellow。
- systemd：`ExecStart=/opt/elk/logstash-7.17.20/bin/logstash -f /etc/logstash/conf.d --path.settings /etc/logstash`。

### 7.3 Filebeat（采集 /opt/logs）

- `/etc/filebeat/filebeat.yml`：filestream input `paths: [/opt/logs/*.log]`；`output.logstash.hosts: ["172.16.75.105:5044"]`；自身日志 `/var/log/filebeat`。
- 采集约定：服务日志落 `/opt/logs/*.log` 即自动入链；`mkdir -p /opt/logs`。
- systemd：`ExecStart=/opt/elk/filebeat-7.17.20/bin/filebeat -c /etc/filebeat/filebeat.yml --path.home /opt/elk/filebeat-7.17.20 --path.data /var/lib/filebeat --path.logs /var/log/filebeat`（root 运行以读各类日志）。

### 7.4 全链路验证

```bash
bash /opt/packages/mw-elk.sh verify
# 期望：三服务 active；5601/5044/9600 监听；
# 测试日志行 20s 内命中 service-logs-<日期> 索引；kibana api/status 返回 7.17.20
```

## 八、Redis 与 Nacos（既有，转 systemd 托管）

两者原先为手工启动（非 systemd），服务器重启后不会自启（2026-11-29 实际发生：Redis / Nacos 未起，授权中心与网关启动失败）。
现统一由 systemd 托管并 enable，一键脚本 `/opt/packages/mw-existing.sh`（幂等，会短暂重启两者）：

```bash
bash /opt/packages/mw-existing.sh
# 期望：redis / nacos 均 active + enabled；6379 PONG；http://127.0.0.1:8848/nacos/ 返回 200
```

### 8.1 Redis 6.2.21（6379，/opt/redis/redis-6）

在用的是 `redis-6`（redis-7 为 127.0.0.1:6479 的实验实例，不用）。配置 `/opt/redis/redis-6/redis.conf`：
`bind 0.0.0.0`、`requirepass abcd@123456`、AOF 开启（`appendonly-6.aof`）、`daemonize yes`。

`/etc/systemd/system/redis.service`：

```ini
[Unit]
Description=Redis 6.2.21 (/opt/redis/redis-6, port 6379)
After=network.target
StartLimitIntervalSec=0

[Service]
Type=simple
WorkingDirectory=/opt/redis/redis-6
# 配置文件中 daemonize yes，交给 systemd 托管时改为前台运行
ExecStart=/opt/redis/redis-6/bin/redis-server /opt/redis/redis-6/redis.conf --daemonize no
Restart=on-failure
RestartSec=10
LimitNOFILE=65536

[Install]
WantedBy=multi-user.target
```

手工运维：`/opt/redis/redis-6/bin/redis-cli -a abcd@123456 ping`；日志 `/opt/redis/redis-6/log/redis_6379.log`。

### 8.2 Nacos（8848 / gRPC 9848，/opt/nacos）

必须用 **JDK 17**（`/opt/jdk/jdk-17.0.12`）。`bin/startup.sh` 是 JDK 8 风格脚本：用 `sh` 执行会因 `[[: not found`
退回 JDK 8 参数（`-Djava.ext.dirs`、CMS），在 JDK 17 下报 "Could not create the Java Virtual Machine"；
手工启动须 `JAVA_HOME=/opt/jdk/jdk-17.0.12 bash startup.sh -m standalone`。
systemd 版直接前台运行 Java，参数与该脚本在 JDK 17 下的展开结果一致（堆 512m，适配 3.8G 内存）。

`/etc/systemd/system/nacos.service`：

```ini
[Unit]
Description=Nacos Server (standalone, /opt/nacos, JDK 17)
After=network.target
StartLimitIntervalSec=0

[Service]
Type=simple
WorkingDirectory=/opt/nacos/bin
Environment=JAVA_HOME=/opt/jdk/jdk-17.0.12
Environment=MODE=standalone
ExecStart=/opt/jdk/jdk-17.0.12/bin/java -Xms512m -Xmx512m -Xmn256m -Dnacos.standalone=true -Dnacos.member.list= -Xlog:gc*:file=/opt/nacos/logs/nacos_gc.log:time,tags:filecount=10,filesize=100m --add-opens=java.base/java.lang=ALL-UNNAMED --add-opens=java.base/java.lang.reflect=ALL-UNNAMED --add-opens=java.base/java.util=ALL-UNNAMED -Dnacos.deployment.type=merged -Dloader.path=/opt/nacos/plugins,/opt/nacos/plugins/health,/opt/nacos/plugins/cmdb,/opt/nacos/plugins/selector -Dnacos.home=/opt/nacos -jar /opt/nacos/target/nacos-server.jar --spring.config.additional-location=file:/opt/nacos/conf/ --logging.config=/opt/nacos/conf/nacos-logback.xml --server.max-http-request-header-size=524288 nacos.nacos
Restart=on-failure
RestartSec=10
TimeoutStartSec=180

[Install]
WantedBy=multi-user.target
```

日志 `/opt/nacos/logs/`；管理平台 http://172.16.75.105:8080/。

## 九、验证清单

| 检查 | 命令 | 期望 |
| --- | --- | --- |
| Redis | `systemctl is-active redis`；`redis-cli -a abcd@123456 ping` | active / PONG |
| Nacos | `systemctl is-active nacos`；`curl -s -o /dev/null -w '%{http_code}' http://127.0.0.1:8848/nacos/` | active / 200 |
| MinIO 健康 | `curl http://172.16.75.105:9000/minio/health/live` | 200 |
| MinIO 账号 | boto3 `list_buckets`（root/12345678） | 返回桶列表 |
| MinIO 版本 | `/opt/minio/minio --version` | RELEASE.2025-10-15T17-29-55Z |
| MongoDB 认证 | pymongo `authSource=mongo-test` ping | `{'ok': 1.0}` |
| ES 认证/健康 | `curl -u elastic:abcd@123456 :9200/_cluster/health` | green |
| Kibana | `curl -u elastic:abcd@123456 :5601/api/status` | 7.17.20 |
| 日志全链路 | `echo test >> /opt/logs/demo.log` 后查 `service-logs-*/_search` | 命中 |
| RocketMQ（启动后） | `systemctl is-active rocketmq-{nameserver,broker,dashboard}` | active ×3 |
| RocketMQ 注册 | `mqadmin clusterList -n 127.0.0.1:9876` | broker-a 在线 |
| 内存 | `free -h` | 常驻集 available ≥ 1G |

## 十、踩坑记录

| 现象 | 根因 | 修复 |
| --- | --- | --- |
| dl.min.io 下载 410 Gone | MinIO 社区版停发二进制 | 源码 + Go 编译 |
| fastdl mongodb debian12-arm64 403 | 官方无该组合包 | ubuntu2204-arm64 包兼容 |
| broker 启动即崩（hs_err） | runbroker.sh 堆 8g + AlwaysPreTouch，sed 模式未匹配 | 精确匹配 `-server -Xms8g -Xmx8g` 改 512m |
| `VM option 'UseG1GC' is experimental` | JDK8 ARM 的 G1 为实验特性 | 加 `-XX:+UnlockExperimentalVMOptions` |
| ES bundled JVM `registerNatives` 崩溃 | JDK21.0.2 aarch64 与本机内核不兼容 | `ES_JAVA_HOME=/opt/jdk/jdk-17.0.12` |
| ES 报 `/etc/sysconfig/elasticsearch: No such file` | rpm 布局 bin 脚本依赖 sysconfig | 创建该文件并设 ES_PATH_CONF |
| ES 报 gc.log 目录不存在 | rpm 版 jvm.options 用 /var/log/elasticsearch | 建目录并 chown |
| go build / curl 偶发 `no such host` | VMware NAT DNS 间歇失败 | 关键域名固化 /etc/hosts |
| archive.apache.org ~45KB/s | 官方归档限速 | 华为云 / 清华镜像 |
| GitHub 源码包慢 | 跨境链路 | gh-proxy 加速 + 官方包 sha256 比对 |
| Dashboard 8080 冲突 | Nacos 3.x 管理平台占 8080 | Dashboard 改 8180 |
| 日志索引 yellow | 单节点 ES 副本未分配 | 索引模板 `service-logs` 设 replicas=0 |
| 服务器重启后 Kibana `failed`，日志 `ENOENT /var/run/kibana/kibana.pid`，反复重启后 "Start request repeated too quickly" | `/var/run` 是 tmpfs，重启清空；unit 缺 RuntimeDirectory，且默认 StartLimit 在 ES 未就绪时被打满 | unit 加 `RuntimeDirectory=kibana` + `StartLimitIntervalSec=0` + `RestartSec=10`；`systemctl reset-failed kibana && systemctl start kibana` |
| 服务器重启后 Redis / Nacos 未运行，授权中心与网关启动失败 | 两者原为手工启动，非 systemd 服务，重启后不会自启 | `bash /opt/packages/mw-existing.sh` 转 systemd 托管并 enable（2026-11-29 已完成） |
| Nacos `startup.sh` 报 "Could not create the Java Virtual Machine"（`-Djava.ext.dirs is not supported`） | 用 `sh` 执行导致 `[[: not found`，退回 JDK 8 参数，而 JAVA_HOME 为 JDK 17 | `bash` 执行且 `JAVA_HOME=/opt/jdk/jdk-17.0.12`；日常直接用 `systemctl start nacos` |

## 十一、内存预算与常驻策略

| 服务 | 常驻内存约 | 常驻 |
| --- | --- | --- |
| MySQL + Redis + Nacos（既有） | 1.6G | 是 |
| MinIO | 0.15G | 是 |
| MongoDB（cache 0.3G） | 0.35G | 是 |
| ES（堆 512m） | 0.7G | 是 |
| Kibana（Node） | 0.35G | 是 |
| Logstash（堆 256m） | 0.45G | 是 |
| Filebeat | 0.08G | 是 |
| RocketMQ NS 256m + Broker 512m + Dashboard 256m | 1.1G | **否，按需** |

ELK 全栈常驻后实测 available ≈ 1.2G；再启 RocketMQ 三服务会逼近红线，建议先停 Kibana 或 Logstash 再启 RocketMQ。

## 十二、重装 / 卸载提示

- 既有 Redis / Nacos 重新接管或重建 unit：`bash /opt/packages/mw-existing.sh`。

- 重装单件：`bash /opt/packages/mw-install.sh <minio|mongo|rocketmq|es>`；ELK 扩展：`bash /opt/packages/mw-elk.sh <kibana|logstash|filebeat>`（脚本幂等：已存在的目录跳过解压）。
- 卸载某件：`systemctl disable --now <服务>` 后删除对应 `/opt/` 目录与 `/etc/systemd/system/<服务>.service`；ES 另需清理 `/etc/sysconfig/elasticsearch`、`/var/{log,lib}/elasticsearch`。
- 安装包与日志保留在 `/opt/packages/`；rpm 原始包（ES/Kibana/Logstash/Filebeat）与解包中间目录 `/opt/elk/*-rpm` 已于 2026-11-30 清理（重装需重新 `download`），zip/tgz 包（MongoDB/RocketMQ/MinIO 源码等）仍保留。