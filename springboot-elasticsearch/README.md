# springboot-elasticsearch

Elasticsearch 7.17.20 三种访问方式并存示例：Spring Data Repository、REST 客户端工具、自定义 DAO 复杂检索。

## 一、技术栈

| 项 | 说明 |
|---|---|
| Spring Boot | 3.5.16（随根 pom，JDK 21） |
| 搜索 | Elasticsearch 7.17.20 |
| 访问方式 | `DiscussPostRepository`（Spring Data）/ `ElasticsearchUtils`（REST 客户端）/ `ShopDao/Impl`（自定义复杂检索） |

## 二、环境准备（中间件与账号）

| 中间件 | 地址 | 账号 / 密码 |
|---|---|---|
| Elasticsearch | http://172.16.75.110:9200 | `elastic / abcd@123456` |
| Elasticsearch 备用实例 | http://172.16.75.105:9200 | 7.17.20（rpm 解包安装，常驻）；账号同上；切换时改 `application-dev.yml` 的 uris |

连接信息字面量写在 `src/main/resources/application-dev.yml`（`spring.elasticsearch.uris`）。

## 三、启动

```bash
mvn clean package -pl springboot-elasticsearch -am -DskipTests
java -jar springboot-elasticsearch/target/*.jar
# 或 IDE 直接运行 ElasticsearchApplication（com.example.elk）
```

- 端口 **9070**，无 context-path
- 先建索引：`curl -X POST http://localhost:9070/index/createIndex`

## 四、主要接口

| 接口 | 方法 | 说明 |
|---|---|---|
| `/index/createIndex` | POST | 创建索引与 mapping |
| `/discussPost/addDiscussPost` | POST | 写入帖子文档（Repository 方式） |
| `/discussPost/findAllDiscussPost` | POST | 查询帖子 |
| `/discussPost/removeDiscussPostById` | POST | 按 id 删除文档 |
| `/shop/**` | POST | 自定义 DAO 复杂检索（布尔组合 / 聚合等） |

## 五、代码结构

```
com.example.elk
├── controller        IndexController / DiscussPostController / ShopController
├── repository        DiscussPostRepository（Spring Data ES）
├── dao               ShopDao / ShopDaoImpl（复杂检索）
└── utils             ElasticsearchUtils（REST 客户端封装）
```

## 六、注意事项

- ES 7.x 与 8.x 客户端不兼容，本模块锁定 7.17.20，勿随 Boot 传递版本升级。
- 项目约定见仓库根 [AGENTS.md](../AGENTS.md)。