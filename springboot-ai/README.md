# springboot-ai

AI 专题聚合：Spring AI / LangChain4j / Spring AI Alibaba（DashScope）/ AgentScope 多智能体。

## 子模块与文档

| 子模块 | 技术栈 | 端口 | 文档 |
|---|---|---|---|
| springboot-spring-ai | Spring AI 2.1.0 / Spring Boot 4.2.0 | 8088 | [模块 README](springboot-spring-ai/README.md) |
| springboot-langchain4j | LangChain4j 1.0.0 | 9620 | 本文件 |
| springboot-ai-alibaba-items / hello | Spring AI Alibaba（DashScope） | 8080 | 本文件 |
| springboot-ai-alibaba-items / tcm | Spring AI Alibaba 中医多智能体 | 见模块配置 | 本文件（resources/agents 配置） |
| springboot-agent-scope | AgentScope Java 2.0.4，旅游多智能体 + RAG | 见模块配置 | [模块 README](springboot-agent-scope/README.md) 与其 docs/（架构/开发指南/RAG/长期记忆） |

## 环境准备（账号）

| 依赖 | 说明 |
|---|---|
| DashScope API Key | 阿里云百炼平台申请（`sk-` 开头），配置到各模块 `application.yml` 的 api-key；hello 模块当前为环境变量占位示例，运行前替换为自己的 Key |
| MySQL / PostgreSQL(pgvector) | agent-scope 使用：知识正文 MySQL + 向量检索 PostgreSQL，连接信息见其模块配置与 README |

> API Key 属个人凭据，不要提交真实 Key 到仓库。

## springboot-spring-ai 学习模块

该模块独立于仓库内 Spring Boot 3.5 技术线，使用 Spring Boot 4.2.0 + Spring AI 2.1.0 + Spring MVC/Tomcat，避免影响其他子模块。已完成基础问答、SSE、Embedding、模型检查、Tool Calling、结构化输出、知识整理、内存 RAG、Session 会话记忆、MySQL/JPA + pgvector 持久化、MCP Server/Client，以及 Actuator + Micrometer Observation + Prometheus 指标导出。

本地模型配置位于模块 `application.yml`，`base-url` 必须保留 `/v1`。本地演示 API Key 按用户要求保留在配置文件中；生产环境必须使用密钥管理，不要把真实凭据写入文档、日志或提交到 Git。

```bash
# 默认 memory 模式不需要数据库；持久化模式所需环境变量见模块 README
mvn -f springboot-ai/springboot-spring-ai/pom.xml clean package -DskipTests
java -jar springboot-ai/springboot-spring-ai/target/springboot-spring-ai.jar
```

| 接口 | 方法 | 用途 |
|---|---|---|
| `/api/ai/chat` | POST | 普通问答，返回模型、结束原因和 Token 用量 |
| `/api/ai/chat/stream` | POST | SSE 流式问答，事件为 `content`、`reasoning`、`error`、`done` |
| `/api/ai/embedding` | POST | 批量文本向量化，返回向量和维度 |
| `/api/ai/model-check` | GET | 真实调用 Chat 与 Embedding 检查连通性 |
| `/api/ai/capabilities/tool-calling` | POST | 探测本地服务是否支持工具调用 |
| `/api/ai/capabilities/structured-output` | POST | 探测 JSON Schema 结构化输出 |
| `/api/ai/knowledge/documents` | POST / GET | 知识文档入库与列表 |
| `/api/ai/knowledge/documents/{documentId}` | GET | 查询单篇知识文档 |
| `/api/ai/knowledge/stats` | GET | 统计文档、切片和向量数量 |
| `/api/ai/knowledge/search` | POST | Embedding + 相似度检索 |
| `/api/ai/knowledge/organize` | POST | 将文档整理为结构化知识卡片 |
| `/api/ai/knowledge/ask` | POST | 手动 RAG 知识问答，可引用检索片段 |
| `/api/ai/conversations/chat` | POST | Session 多轮会话，可选沿用 conversationId |
| `/api/ai/conversations/{conversationId}` | GET / DELETE | 查询或删除会话历史 |
| `/api/ai/mcp/info` | GET | 连接本地 MCP Server 并获取初始化信息 |
| `/api/ai/mcp/tools` | GET | 发现 MCP Server 提供的工具 |
| `/api/ai/mcp/tools/call` | POST | 调用 MCP 工具 |
| `/actuator/metrics` | GET | 查看 Micrometer Observation 指标 |
| `/actuator/prometheus` | GET | 导出 Prometheus 格式指标 |

五个阶段均已完成，分阶段接口说明、启动命令和真实联调结果见 [Spring AI 学习模块 README](springboot-spring-ai/README.md)。

## 启动

```bash
mvn clean package -pl springboot-ai/springboot-langchain4j -am -DskipTests
java -jar springboot-ai/springboot-langchain4j/target/*.jar
# 其余子模块同理；部分 AI 模块默认 8080，同时启动需调整端口
```

## 学习路径建议

1. `springboot-ai-alibaba-hello`：通义模型对话入门（一个 Controller 跑通）。
2. `springboot-langchain4j` / `springboot-spring-ai`：两大 Java AI 框架的 Chat 抽象对比。
3. `springboot-ai-alibaba-tcm`：多智能体资源配置（resources/agents）。
4. `springboot-agent-scope`：完整多智能体 + RAG + 长期记忆实战（拆分 api/travel 两模块）。

项目约定见仓库根 [AGENTS.md](../AGENTS.md)。