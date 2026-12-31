# AgentScope Harness 全能力学习台

本模块是 **AgentScope Java 2.0.4 + Spring Boot 3.5.16** 的 Harness 学习台，把官方文档「核心组件」与「Harness」两大板块的 **17 个知识点**逐项做成可运行、可观察、可对照的 Demo。与 `springboot-agent-scope-travel`（旅游多智能体 + RAG 业务实战）不同，这里**不接任何数据库**，全部状态落在本地文件，专注于把 HarnessAgent 的内部机制「摊开」给学习者看。

代码面向熟悉 JDK 8 的开发者：显式 getter/setter、不用 Lombok、关键机制配中文注释，避免简写妨碍理解 AI 技术本身。运行依赖 JDK 21（AgentScope 2.0.4 要求），不能用 JDK 8 运行。

> Java API 以 [AgentScope Java 2.0 文档](https://java.agentscope.io/v2) 为准；`docs.agentscope.io` 对应 Python 版，不要混用。

## 17 个知识点 → 代码 → 接口对照

| # | 知识点 | 核心装配 / 类 | 观察接口 |
|---|---|---|---|
| 1 | 智能体 Agent | `labBareAgent`（裸 ReActAgent）vs `labCoreAgent` / `labHarnessAgent`（HarnessAgent） | `POST /harness/agent/chat`、`/react-chat` |
| 2 | 消息与事件 Msg / AgentEvent | `LabChatRequest` / `LabChatResponse`、`AgentBasicController.sendEvent` | `POST /harness/agent/stream`（SSE） |
| 3 | Middleware | `LabAuditMiddleware`(order=20)、`LabTimeHintMiddleware`(order=10) | `GET /harness/middleware/trace` |
| 4 | Model | `labModel`（OpenAIChatModel）、`ModelInfoVo` | `GET /harness/model/info` |
| 5 | Permission System | `labPermissionAgent`、`PermissionMode/Rule/Behavior`、`LabPermissionService` | `/harness/permission/*` |
| 6 | Tool | `LabTravelTools`、`Toolkit`、`LabToolService` | `/harness/tools/*` |
| 7 | 上下文与 AgentState | `labStateStore`（JsonFileAgentStateStore）、`LabAgentStateService` | `/harness/state/*` |
| 8 | Harness 架构 | `LabHarnessAgentService.architecture()` | `GET /harness/harness/architecture` |
| 9 | 上下文压缩 | `CompactionConfig`、`COMPACTION_TRIGGER_MESSAGES=8` / `KEEP=4` | `GET /harness/harness/compaction` |
| 10 | 工作区 Workspace | `prepareWorkspace`、AGENTS.md、`LabWorkspaceService` | `/harness/workspace/*` |
| 11 | 记忆 Memory | `MemoryConfig`、MEMORY.md、flush / consolidation 提示词 | `/harness/memory/*` |
| 12 | 文件系统 Filesystem | `LocalFilesystemSpec` / `RemoteFilesystemSpec` / `DockerFilesystemSpec`、`LabSharedStateStore` | `/harness/filesystem/*` |
| 13 | 沙箱 Sandbox | `labSandboxAgent`（条件装配）、`DockerFilesystemSpec` | `GET /harness/sandbox/info` |
| 14 | 子 Agent Subagent | `labOrchestratorAgent` + `labWeatherSubagent` / `labBudgetSubagent` | `/harness/orchestrator/*` |
| 15 | 技能 Skill | `seedSkill(travel-planning)`、`load_skill_through_path` | `GET /harness/orchestrator/skills` |
| 16 | 计划模式 Plan Mode | `labPlannerAgent`、`enablePlanMode()`、`LabPlanService` + `LabHitlSession` | `/harness/planner/*` |
| 17 | Channel / Gateway | `labGateway`（GatewayBootstrap）+ `labChatUiChannel`（ChatUiChannel） | `/harness/channel/*` |

人工确认（HITL）是知识点 5 与 16 共用的机制：`RequireUserConfirmEvent` 暂停 → `ConfirmResult` 恢复，统一封装在 `LabHitlSession`。

## 模块结构

```text
springboot-agent-scope-harness
├── pom.xml                         # 依赖 agentscope-core / model-openai / harness，repackage 显式 mainClass + finalName
├── README.md                       # 本文件
├── docs
│   └── harness-learning-guide.md   # 17 个知识点逐项详解 + 实测 curl 场景
└── src/main
    ├── java/com/example/agentscope/harness
    │   ├── AgentScopeHarnessApplication.java
    │   ├── config                  # HarnessLabConfiguration（装配中心）、HarnessLabProperties
    │   ├── agent                   # LabPrompts（全部提示词 / 技能正文集中管理）
    │   ├── middleware              # LabAuditMiddleware、LabTimeHintMiddleware
    │   ├── tool                    # LabTravelTools（query_weather / calculate_budget / itinerary_template）
    │   ├── state                   # LabSharedStateStore（远程文件系统要求的分布式状态存储委托包装）
    │   ├── model                   # 请求 / 响应 / 视图模型（显式 getter/setter）
    │   ├── service                 # 各知识点演示服务 + LabHitlSession（HITL 通用助手）
    │   └── controller              # 各知识点 HTTP 入口
    └── resources
        └── application.yml         # 端口 8095，模型 / 工作区 / 沙箱配置（无占位符，密钥运行时注入）
```

## 学习台里的 Agent 一览

所有 Agent 共享同一个 `labModel` 与 `labStateStore`，但名称、提示词、能力开关、工作区各自独立：

| Agent | 定位 | 关键能力开关 |
|---|---|---|
| `lab-bare-react` | 裸 ReActAgent 内核对照组 | 只有提示词 + 工具 + 中间件，无 Harness 增值 |
| `lab-core` | HarnessAgent 干净底座 | 关闭全部高级能力，只留工作区上下文注入 |
| `lab-intent` | 结构化输出意图分类器 | `call(msgs, LabRouteDecision.class, ctx)` |
| `lab-permission` | 权限系统 + HITL | 文件 / shell 工具 + allow / ask / deny 规则 |
| `lab-harness` | 全能力主 Agent | 工作区 + 压缩 + 记忆（也是 Channel 网关的主 Agent） |
| `lab-shared` | 远程共享文件系统 | RemoteFilesystemSpec + InMemoryStore + GLOBAL |
| `lab-sandbox` | Docker 沙箱（条件装配） | DockerFilesystemSpec，`sandbox-enabled=true` 才存在 |
| `lab-orchestrator` | 子 Agent 编排 + 技能 | 两个子 Agent + travel-planning 技能 |
| `lab-planner` | 计划模式 | PLAN 只读 → plan_exit 确认 → BUILD 执行 |

## 快速启动

### 1. 准备本地模型服务

启动 OpenAI 兼容服务（本地 omlx / vLLM 等），确认可访问：

```text
Base URL: http://127.0.0.1:8000/v1
Model:    Qwen3.6-35B-A3B-5bit
```

### 2. 运行时注入模型密钥

**密钥不写入配置文件、文档、日志或 Git**。启动前在当前终端注入（二选一）：

```bash
# 方式一：环境变量（OpenAIChatModel 装配时按 配置项 → 环境变量 顺序解析）
export AGENTSCOPE_API_KEY="你的密钥"

# 方式二：启动参数
java -jar ... --harness.lab.api-key="你的密钥"
```

两者都没有时配置校验会阻止启动。

### 3. 构建

```bash
mvn clean install -pl springboot-ai/springboot-agent-scope/springboot-agent-scope-harness -am -DskipTests
```

### 4. 启动（基础形态，不含 Docker 沙箱）

```bash
java -jar springboot-ai/springboot-agent-scope/springboot-agent-scope-harness/target/springboot-agent-scope-harness.jar
```

默认端口 **8095**。状态与工作区落在模块运行目录的 `.agentscope-data/harness-lab/` 下。

### 5. 开启 Docker 沙箱演示（知识点 13，可选）

沙箱默认关闭。开启需要本机有 `docker` CLI，且 `DOCKER_HOST` 指向可用守护进程。本学习台用远程服务器上的 Docker：

```bash
# 服务器需已拉取镜像（默认 ubuntu:22.04），并配置好 SSH 免密
export DOCKER_HOST=ssh://root@<你的Docker服务器>
java -jar springboot-ai/springboot-agent-scope/springboot-agent-scope-harness/target/springboot-agent-scope-harness.jar \
  --harness.lab.sandbox-enabled=true
```

`DockerSandbox` 底层用 `docker` CLI（ProcessBuilder 继承环境变量），无需 Java Docker 客户端依赖。`GET /harness/sandbox/info` 可确认 `enabled / image / dockerHost / agentReady`。

> 沙箱工作区投影是**单向**的（宿主机 → 容器）：默认只把 AGENTS.md / skills / subagents / knowledge 等说明资产注入容器；容器里写的业务文件默认留在容器内，不回传宿主机。

## 接口总览

| 知识点 | 方法 | 路径 | 用途 |
|---|---|---|---|
| 1/2 | POST | `/harness/agent/chat` | HarnessAgent 同步对话 |
| 1 | POST | `/harness/agent/react-chat` | 裸 ReActAgent 对照 |
| 1 | POST | `/harness/agent/structured` | 结构化输出意图分类 |
| 2 | POST | `/harness/agent/stream` | SSE 细粒度事件流 |
| 4 | GET | `/harness/model/info` | 模型装配信息 |
| 3 | GET | `/harness/middleware/trace` | 中间件洋葱链与调用轨迹 |
| 6 | GET | `/harness/tools/schemas` | 工具 JSON Schema |
| 6 | POST | `/harness/tools/call` | 直接调用单个工具 |
| 6 | GET | `/harness/tools/groups` | 工具分组 |
| 6 | POST | `/harness/tools/groups/activate` | 激活工具分组 |
| 5 | POST | `/harness/permission/chat` | 权限演示对话（write_file 触发确认） |
| 5 | GET | `/harness/permission/pending` | 待确认工具调用 |
| 5 | POST | `/harness/permission/confirm` | 批准 / 拒绝 |
| 5 | GET / POST | `/harness/permission/mode` | 查看 / 切换权限模式 |
| 5 | GET | `/harness/permission/rules` | allow / ask / deny 规则 |
| 7 | GET | `/harness/state/view` | 查看会话 AgentState |
| 7 | POST | `/harness/state/clear` | 清空会话上下文 |
| 7 | GET | `/harness/state/files` | 状态持久化文件列表 |
| 8 | GET | `/harness/harness/architecture` | HarnessAgent 内部装配总览 |
| 8/9 | POST | `/harness/harness/chat` | 全能力主 Agent 对话 |
| 9 | GET | `/harness/harness/compaction` | 压缩状态（消息数 / 摘要 / 阈值） |
| 10 | GET | `/harness/workspace/tree` | 工作区文件树 |
| 10 | GET | `/harness/workspace/agents-md` | AGENTS.md 内容 |
| 11 | GET | `/harness/memory/files` | 记忆文件列表 |
| 11 | GET | `/harness/memory/content` | MEMORY.md / 每日日志内容 |
| 12 | GET | `/harness/filesystem/info` | 三种文件系统形态对照 |
| 12 | POST | `/harness/filesystem/chat` | 指定 harness / shared / sandbox 对话 |
| 13 | GET | `/harness/sandbox/info` | 沙箱启用状态与连接信息 |
| 14/15 | GET | `/harness/orchestrator/subagents` | 子 Agent 声明 |
| 15 | GET | `/harness/orchestrator/skills` | 框架发现的技能 |
| 14 | GET | `/harness/orchestrator/tools` | 编排 Agent 工具面 |
| 14/15 | POST | `/harness/orchestrator/chat` | 编排对话（派发子 Agent / 加载技能） |
| 16 | POST | `/harness/planner/chat` | 计划演示对话 |
| 16 | GET | `/harness/planner/pending` | 待确认 plan_exit |
| 16 | POST | `/harness/planner/confirm` | 批准进入 BUILD / 拒绝留在 PLAN |
| 16 | GET | `/harness/planner/phase` | 当前阶段 PLAN / BUILD |
| 17 | GET | `/harness/channel/info` | 网关与通道路由配置 |
| 17 | POST | `/harness/channel/chat` | 经网关通道对话 |
| 17 | POST | `/harness/channel/stream` | 通道 SSE 事件流 |
| 17 | GET | `/harness/channel/outbound` | 取出主动出站消息 |

## 推荐代码阅读顺序

1. `HarnessLabProperties` / `application.yml`：先看可配置项与端口。
2. `HarnessLabConfiguration.labModel` / `labStateStore`：模型与状态存储是一切的基础。
3. `labBareAgent` → `labCoreAgent`：对照裸内核与 Harness 干净底座，理解 Harness 包装了什么。
4. `LabAuditMiddleware` / `LabTimeHintMiddleware` + `ModelInfoController`：理解中间件洋葱模型。
5. `LabTravelTools` + `LabToolService`：理解工具注册、Schema、分组与直接调用。
6. `labPermissionAgent` + `LabPermissionService` + `LabHitlSession`：理解权限判定顺序与 HITL 暂停 / 恢复。
7. `LabAgentStateService`：理解 AgentState 按 (agentId, userId, sessionId) 隔离与文件持久化。
8. `labHarnessAgent` + `LabHarnessAgentService`：理解压缩、记忆、工作区如何装配与观察。
9. `LabWorkspaceService`：理解 AGENTS.md 注入与记忆文件。
10. `labSharedAgent` / `labSandboxAgent` + `LabFilesystemService` + `LabSharedStateStore`：理解三种文件系统形态。
11. `labWeatherSubagent` / `labBudgetSubagent` / `labOrchestratorAgent` + `LabOrchestratorService`：理解子 Agent 派发与技能加载。
12. `labPlannerAgent` + `LabPlanService`：理解计划模式两阶段与 plan_exit 确认。
13. `labGateway` / `labChatUiChannel` + `LabChannelService`：理解网关路由与通道。

逐项详解与实测场景见 [Harness 学习指南](docs/harness-learning-guide.md)。

## 当前边界

- 不接数据库：状态、工作区、记忆全部本地文件；`lab-shared` 的远程存储用演示内存实现（重启即清空），生产可换 Redis / 数据库 BaseStore。
- 远程文件系统要求分布式 AgentStateStore，单机演示用 `LabSharedStateStore` 委托包装满足契约；Docker 沙箱用本地状态存储只会告警（状态不跨 JVM 存活）。
- 模型密钥仅运行时注入；Docker 服务器地址通过 `DOCKER_HOST` 环境变量传入，凭据不写入仓库。
- 本地小模型生成质量有限，计划模式 / 编排偶尔需要追问才会完整执行工具链，属模型行为而非代码缺陷。
- 按项目约定不编写测试代码，功能通过编译、打包、启动与实际调用接口验证。