# springboot-ai

AI 专题聚合：Spring AI / LangChain4j / Spring AI Alibaba（DashScope）/ AgentScope 多智能体。

## 子模块与文档

| 子模块 | 技术栈 | 端口 | 文档 |
|---|---|---|---|
| springboot-spring-ai | Spring AI 1.0.0 | 见模块 application.yml | 本文件 |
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

## 启动

```bash
mvn clean package -pl springboot-ai/springboot-langchain4j -am -DskipTests
java -jar springboot-ai/springboot-langchain4j/target/*.jar
# 其余子模块同理；多个 AI 模块默认 8080，同时启动需调整端口
```

## 学习路径建议

1. `springboot-ai-alibaba-hello`：通义模型对话入门（一个 Controller 跑通）。
2. `springboot-langchain4j` / `springboot-spring-ai`：两大 Java AI 框架的 Chat 抽象对比。
3. `springboot-ai-alibaba-tcm`：多智能体资源配置（resources/agents）。
4. `springboot-agent-scope`：完整多智能体 + RAG + 长期记忆实战（拆分 api/travel 两模块）。

项目约定见仓库根 [AGENTS.md](../AGENTS.md)。