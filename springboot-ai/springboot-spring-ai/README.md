# springboot-spring-ai

面向有 JDK 8 经验的 Java 开发者的 Spring AI 学习项目。示例使用显式 Java 语法和中文注释，覆盖从基础模型调用到 RAG、会话记忆、数据库持久化、MCP 与可观测性的完整路径。

## 1. 技术栈与运行模式

| 项目 | 版本 / 说明 |
|---|---|
| Java | 源码按 JDK 21 编译，运行环境需要 JDK 21 或更高版本 |
| Spring Boot | 4.2.0 |
| Spring AI | 2.1.0 |
| Web | Spring MVC + Tomcat 11 |
| 模型协议 | OpenAI 兼容 API |
| Chat 模型 | `Qwen3.6-35B-A3B-5bit` |
| Embedding 模型 | `Qwen3-Embedding-0.6B` |
| 向量维度 | 1024 |
| 默认端口 | 8088 |

本模块的 `pom.xml` 直接继承 `spring-boot-starter-parent:4.2.0`，并通过 `<relativePath/>` 与仓库内 Spring Boot 3.5 技术线隔离。因此应使用模块自己的 POM 构建，不要把它混入旧 Boot 版本的依赖解析过程。

项目提供两种互斥的运行模式：

- `memory`：默认模式。知识文档和向量保存在 JVM 内存中，会话保存在内存 Session 仓库中，重启后数据丢失。
- `persistent`：知识文档、片段和会话事件保存到 MySQL；向量保存到 PostgreSQL pgvector，重启后数据保留。

两种模式通过 `@Profile` 选择仓储实现，上层 Service 和 Controller 不需要改变。

## 2. 本地模型与快速启动

本地 OpenAI 兼容服务需要同时提供 Chat 和 Embedding 两个模型，默认地址为 `http://127.0.0.1:8000/v1`。`base-url` 必须保留 `/v1`，否则 OpenAI SDK 会请求错误路径。

先确认本地服务可用，再编译模块：

```bash
cd /Users/zhaojh/IdeaProjects/jdk21_projects/maven_projects/springboot-collection-jdk21
mvn -f springboot-ai/springboot-spring-ai/pom.xml clean package -DskipTests
```

启动内存模式：

```bash
java -jar springboot-ai/springboot-spring-ai/target/springboot-spring-ai.jar \
  --spring.profiles.active=memory
```

内存模式不需要 MySQL 或 PostgreSQL。`application-memory.yml` 显式排除了 JPA、DataSource 与 pgvector 自动配置，避免类路径中存在数据库依赖时尝试连接数据库。

### 2.1 持久化模式

持久化模式使用两个独立数据库：

- MySQL：业务事实数据，包括知识文档、知识片段、会话和会话事件。
- PostgreSQL：仅保存向量，通过 pgvector 执行相似度检索。

先在当前终端设置下面两个环境变量，值使用本机实际密码，不要写入项目配置文件、文档或日志：

```bash
export APP_PERSISTENCE_MYSQL_PASSWORD
export APP_PERSISTENCE_PGVECTOR_PASSWORD
```

Spring Boot 会把环境变量 relaxed binding 到 `app.persistence.mysql.password` 和 `app.persistence.pgvector.password`，因此配置文件中不需要也不允许使用 `${...}` 占位符。

启动持久化模式：

```bash
java -jar springboot-ai/springboot-spring-ai/target/springboot-spring-ai.jar \
  --spring.profiles.active=persistent
```

首次启动时，JPA 会根据实体自动创建 MySQL 表，`PgVectorStore` 会创建向量表。当前配置使用 `dd-auto: update`，适合学习环境；生产环境应改用 Flyway 或 Liquibase 管理版本化迁移。

## 3. 分阶段学习路线

| 阶段 | 能力 | 重点类 |
|---|---|---|
| 1 | 普通问答、SSE、Embedding、真实模型检查、Tool Calling、结构化输出 | `ChatService`、`EmbeddingService`、`CapabilityService` |
| 2 | 文档切分、内存向量检索、知识整理、手动 RAG | `TextChunker`、`InMemoryCosineVectorStore`、`KnowledgeOrganizationService`、`KnowledgeAssistantService` |
| 3 | 多轮会话、消息窗口、历史查询、会话删除 | `SessionConfiguration`、`ConversationService`、`JpaSessionRepository` |
| 4 | MySQL + JPA、PostgreSQL + pgvector、重启持久化 | `PersistenceConfiguration`、`JpaKnowledgeDocumentRepository`、`PgVectorKnowledgeVectorStore` |
| 5 | MCP 工具服务与客户端、Actuator、Micrometer Observation、Prometheus | `KnowledgeMcpTools`、`McpClientLearningService`、`McpClientController` |

### 3.1 第一阶段：理解模型抽象

普通问答：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"请用三句话介绍 Spring AI"}'
```

流式问答使用同一个请求体，地址改为 `/api/ai/chat/stream`。SSE 事件类型包括 `content`、`reasoning`、`error` 和 `done`。

批量向量化：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/embedding \
  -H 'Content-Type: application/json' \
  -d '{"texts":["Spring AI 是做什么的？","什么是 RAG？"]}'
```

真实模型检查：

```bash
curl http://127.0.0.1:8088/api/ai/model-check
```

能力探测：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/capabilities/tool-calling
curl -X POST http://127.0.0.1:8088/api/ai/capabilities/structured-output
```

Spring AI 2.1 的 Prompt options 不会自动与模型默认 options 合并。代码在需要覆盖温度或 Token 上限时，会先从 `chatModel.getOptions()` 克隆默认配置，避免丢失 `base-url`、模型名和 API Key。

### 3.2 第二阶段：理解 RAG 的每一步

知识文档入库：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/knowledge/documents \
  -H 'Content-Type: application/json' \
  -d '{
    "title":"Spring AI 会话记忆",
    "content":"SessionRepository 负责保存会话和事件。SessionMemoryAdvisor 会在调用模型前注入历史消息，并在回答后追加新消息。",
    "source":"Spring AI 学习示例"
  }'
```

接口返回 `documentId`。随后可以执行检索：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/knowledge/search \
  -H 'Content-Type: application/json' \
  -d '{"query":"会话事件保存在哪里？","topK":3}'
```

检索流程刻意保持透明：

1. `TextChunker` 优先在段落或句末标点处切分，并保留重叠窗口。
2. `EmbeddingModel` 把知识片段和查询转换为向量。
3. `memory` 模式显式循环计算余弦相似度，帮助理解算法本身。
4. `persistent` 模式调用 `PgVectorStore.similaritySearch`，由数据库执行向量检索。
5. `KnowledgeAssistantService` 把命中片段拼入系统提示词，再调用 Chat 模型，并提示模型使用 `[1]`、`[2]` 标注来源。

知识整理：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/knowledge/organize \
  -H 'Content-Type: application/json' \
  -d '{"documentId":"替换为入库接口返回的 documentId"}'
```

整理结果包含 `title`、`keyPoints`、`conclusion`，并通过 `ChatClient.call().entity(...)` 映射为 Java 对象。摘要同时写回知识文档，便于重启后继续读取。

### 3.3 第三阶段：理解 Spring AI 2.1 Session

第一轮不传 `conversationId`，服务会生成新的 UUID：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/conversations/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"请记住我的昵称是小林，下一轮我会问。"}'
```

第二轮沿用返回的 `conversationId`：

```bash
curl -X POST http://127.0.0.1:8088/api/ai/conversations/chat \
  -H 'Content-Type: application/json' \
  -d '{
    "conversationId":"替换为第一轮返回的 conversationId",
    "message":"我的昵称是什么？"
  }'
```

查询和删除：

```bash
curl http://127.0.0.1:8088/api/ai/conversations/替换为会话编号
curl -X DELETE http://127.0.0.1:8088/api/ai/conversations/替换为会话编号
```

Spring AI 2.1 已弃用旧的 `ChatMemory` 系列 API。本项目使用：

- `SessionService`：会话生命周期和事件访问入口。
- `SessionRepository`：会话存储抽象。
- `SessionMemoryAdvisor`：把历史事件转换为 Prompt 消息。
- `EventFilter.lastN(20)`：只保留最近 20 条事件，避免历史无限增长。

系统提示词由每次请求提供，不默认写入 Session。这样不同请求可以调整系统约束，同时只把用户问题和助手回答沉淀为会话历史。

### 3.4 第四阶段：理解业务库与向量库分工

`persistent` 模式的核心表如下：

| 数据库 | 表 | 用途 |
|---|---|---|
| MySQL | `ai_knowledge_document` | 文档标题、正文、来源、摘要 JSON |
| MySQL | `ai_knowledge_chunk` | 切分片段，唯一约束为 `documentId + chunkIndex` |
| MySQL | `ai_conversation_session` | 会话创建时间、过期时间、元数据、事件版本 |
| MySQL | `ai_conversation_event` | 按 `eventIndex` 追加的会话事件 |
| PostgreSQL | `public.spring_ai_knowledge_vector` | 片段 ID、文本、元数据和 1024 维向量 |

两个 DataSource 都是独立 Hikari 连接池：

- `mysqlDataSource` 标记为 `@Primary`，供 JPA 和默认 `JdbcTemplate` 使用。
- `pgVectorJdbcTemplate` 明确绑定 PostgreSQL 数据源。
- `PgVectorStore` 手工声明为 Bean，避免自动配置误用 MySQL 的 `JdbcTemplate`。
- 片段 ID 形如 `documentId-0`，不是 UUID，因此使用 `PgIdType.TEXT`。
- 距离类型使用 `COSINE_DISTANCE`，与内存模式的余弦相似度保持一致。

会话事件采用追加式写入。`appendEvent` 先锁定会话行，再写入事件并增加版本号；`appendEvents` 还会校验 `expectedVersion`，避免并发请求覆盖彼此的事件。

### 3.5 第五阶段：理解 MCP 与 Observation

#### MCP Server：把知识库能力暴露给外部智能体

Spring AI 2.1 的 MCP Server 使用 Streamable HTTP，默认端点是 `/mcp`。本项目只暴露两个只读工具：

| 工具 | 作用 | 主要参数 |
|---|---|---|
| `search_knowledge` | 检索知识片段，返回标题、内容和相似度 | `query`、可选 `topK` |
| `get_knowledge_stats` | 返回文档数、片段数和向量数 | 无 |

工具实现位于 `mcp/KnowledgeMcpTools.java`，内部仍调用原有 `KnowledgeBaseService`，因此内存模式和持久化模式共用同一套业务逻辑。工具annotation声明了 `readOnlyHint=true`，帮助 MCP 客户端识别只读操作。

#### MCP Client：观察标准协议握手

学习接口位于 `/api/ai/mcp`：

```bash
curl http://127.0.0.1:8088/api/ai/mcp/info
curl http://127.0.0.1:8088/api/ai/mcp/tools
curl -X POST http://127.0.0.1:8088/api/ai/mcp/tools/call \
  -H 'Content-Type: application/json' \
  -d '{"name":"get_knowledge_stats","arguments":{}}'
```

`McpClientLearningService` 每次请求创建独立 MCP 会话，依次执行 `initialize()`、工具列表或工具调用，最后关闭客户端。这样可以直接观察协议握手，也避免应用启动时连接自身 Server 造成初始化顺序问题。当前本地 SDK 与服务端协商的协议版本为 `2025-11-25`。

#### Observation：用指标回答“模型调用发生了什么”

Actuator 提供 `ObservationRegistry`，Micrometer 把 Spring AI 的观测事件转换为指标，Prometheus Registry 负责导出：

```bash
curl http://127.0.0.1:8088/actuator/metrics
curl http://127.0.0.1:8088/actuator/prometheus
```

真实调用 Chat 与 Embedding 后，可以观察到以下指标：

| Prometheus 指标 | 含义 |
|---|---|
| `gen_ai_client_operation_seconds_count` | 模型操作次数 |
| `gen_ai_client_operation_seconds_sum` | 模型操作累计耗时 |
| `gen_ai_client_operation_seconds_max` | 单次模型操作最大耗时 |
| `gen_ai_client_token_usage_total` | 按 `input`、`output`、`total` 分类的 Token 用量 |

常用标签包括 `gen_ai_operation_name`、`gen_ai_request_model`、`gen_ai_response_model`、`gen_ai_system` 和 `error`。RAG 检索会产生 `embedding` 指标，最终回答会产生 `chat` 指标，因此可以分别分析两个模型的调用次数、延迟和成本。

`management` 必须是 `application.yml` 的根级节点；如果误缩进到 `spring` 下，端点暴露配置会绑定到 `spring.management.*`，表现为只暴露默认的 health 端点。

## 4. 建议的源码阅读顺序

1. `controller/ChatController.java`：先看 HTTP 边界。
2. `service/ChatService.java`：理解 `ChatModel` 和 `ChatClient` 的关系。
3. `service/EmbeddingService.java`：理解批量向量化。
4. `knowledge/TextChunker.java`：理解文档切分。
5. `knowledge/InMemoryCosineVectorStore.java`：理解相似度计算。
6. `service/KnowledgeAssistantService.java`：理解手动 RAG Prompt 组装。
7. `config/SessionConfiguration.java`：理解 Session Advisor 装配。
8. `repository/session/JpaSessionRepository.java`：理解事件持久化。
9. `config/PersistenceConfiguration.java`：理解双数据源与向量存储装配。
10. `knowledge/PgVectorKnowledgeVectorStore.java`：理解 Spring AI 向量存储适配。
11. `mcp/KnowledgeMcpTools.java`：理解如何把已有 Service 暴露为 MCP 工具。
12. `mcp/McpClientLearningService.java`：理解 MCP 客户端握手、调用与资源关闭。
13. `src/main/resources/application.yml`：把模型、MCP、Actuator 与本地客户端配置放在一起阅读。

## 5. 当前验证结果

2026-11-30 已完成以下真实验证：

- 模块 `clean package -DskipTests` 构建成功，未生成测试代码。
- `memory` 模式独立启动成功，知识统计接口返回空知识库。
- `persistent` 模式同时连接 MySQL 与 PostgreSQL 并启动成功。
- 知识文档入库后，MySQL 文档数、片段数与 pgvector 向量数均为 1。
- Embedding 检索能够召回对应片段。
- 同一会话两轮问答能够记住昵称，历史接口返回 4 条消息。
- 应用重启后，知识文档、向量和会话历史仍然存在，第三轮仍能回忆起昵称。
- `memory` 模式完成文档入库、知识整理、向量检索、RAG 问答、两轮会话和 MCP 工具调用。
- `persistent` 模式完成数据库检索、MCP 工具调用、会话保存与应用重启后的记忆恢复。
- MCP 初始化成功，工具列表包含 `search_knowledge` 与 `get_knowledge_stats`，两个工具均调用成功。
- `/actuator/metrics` 与 `/actuator/prometheus` 均返回 200。
- Chat 与 Embedding 均产生 `gen_ai_client_operation_seconds_*` 指标；Chat 产生输入、输出和总 Token 指标，Embedding 产生输入 Token 指标。
- 资源配置文件中未使用 `${...}` 占位符，数据库密码未写入配置文件。

## 6. 学习项目的边界

- MySQL 与 PostgreSQL 是两个独立事务边界，当前没有分布式事务。向量写入失败时，已经写入 MySQL 的文档不会自动回滚，需要运维侧根据统计差异处理。
- `findByMetadata` 当前在内存中过滤会话元数据，`findEvents` 先读取全部事件再应用过滤器，适合学习，不适合大数据量生产场景。
- Session 持久化保存文本、元数据和 Tool Calling 数据；多模态 Media、Reasoning Part 等复杂内容尚未完整持久化。
- pgvector 的表名来自可信配置，不是用户输入。
- MCP Server 当前面向本地学习环境，未增加生产级鉴权；部署到共享网络前应补充访问控制。
- 本地演示配置不包含生产级鉴权、限流、审计和密钥管理能力。
