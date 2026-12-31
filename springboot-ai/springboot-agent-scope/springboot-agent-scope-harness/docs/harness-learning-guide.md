# Harness 学习指南：17 个知识点逐项详解

本指南配合 `springboot-agent-scope-harness` 模块代码阅读，把 AgentScope Java 2.0.4 官方文档「核心组件」（知识点 1–7）与「Harness」（知识点 8–17）逐项讲透：每个知识点给出**概念 → 装配代码 → 观察接口 → 实测场景 → 易错点**。所有 curl 场景均已在本机真实模型 + 远程 Docker 沙箱上跑通。

约定：
- 基础地址 `http://127.0.0.1:8095`，启动方式见模块 [README](../README.md)。
- 密钥仅运行时注入，下文 curl 不含任何凭据。
- 代码路径相对模块根 `springboot-ai/springboot-agent-scope/springboot-agent-scope-harness`。

---

## 第一板块：核心组件

### 知识点 1：智能体 Agent

**概念**：AgentScope 的内核是 `ReActAgent`——「推理（Reason）→ 行动（Act）」循环本体，由提示词、模型、工具、中间件、状态存储构成。`HarnessAgent` 不是另一种内核，而是**包装同一个 ReActAgent**，在其外叠加工作区、压缩、记忆、沙箱、子 Agent 等增值能力。理解二者关系是理解整个 Harness 的起点。

**装配代码**（`config/HarnessLabConfiguration.java`）：
- `labBareAgent`：`ReActAgent.builder()` 直接 build，只有提示词 + 工具 + 审计中间件。
- `labCoreAgent`：`HarnessAgent.builder()` 包装，但刻意 `disableCompaction / disableMemoryHooks / disableFilesystemTools / disableSubagents ...` 关掉全部高级能力，只留工作区上下文注入——作为「干净底座」与裸内核对照。
- `labHarnessAgent`：打开压缩 + 记忆的全能力形态（知识点 8–11）。

`HarnessAgent.getDelegate()` 返回被包装的 `ReActAgent`，所以观察状态时两者统一走 `ReActAgent.getAgentState(...)`。

**观察接口**：`POST /harness/agent/chat`（HarnessAgent）vs `/react-chat`（裸内核）。

**实测**：
```bash
curl -s -X POST http://127.0.0.1:8095/harness/agent/chat \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"s1","message":"用 query_weather 查成都天气"}'
```
两者都能调工具回答，但 `lab-core` 多了工作区上下文注入；把同一问题分别发给两个接口，对照系统提示差异即可看出 Harness 做了什么。

**易错点**：`HarnessAgent` 与 `ReActAgent` 的 `call(...)` 签名一致（返回 `Mono<Msg>`），但 HarnessAgent 的能力大多通过 builder 开关控制，**关闭某能力不等于移除对应工具**——例如工作区会自动注册 `wait_async_results`，没有子任务的 Agent 需手动 `getToolkit().removeTool("wait_async_results")`。

---

### 知识点 2：消息与事件 Msg / AgentEvent

**概念**：`Msg` 是对话消息（role + content blocks），`AgentEvent` 是执行过程的细粒度事件流。2.0 推荐 `streamEvents(...)` 返回 `Flux<AgentEvent>`，逐事件观察「推理 → 工具调用 → 工具结果 → 继续推理 → 最终回答」。

**装配代码**：`controller/AgentBasicController.sendEvent(...)` 把事件子类翻译成教学 JSON：
- `AgentStartEvent` → agentName / sessionId
- `TextBlockDeltaEvent` → delta（逐字增量）
- `ToolCallStartEvent` → toolCallId / toolName
- `ToolResultEndEvent` → toolName / state
- `AgentResultEvent` → 最终 text
- `RequireUserConfirmEvent` → pendingTools（HITL 暂停）
- `AgentEndEvent` → finished

SSE 用 `SseEmitter(0L)`（不超时），`flux.subscribe(onNext, onError, onComplete)`，完成时发 `done` 事件。

**观察接口**：`POST /harness/agent/stream`（produces `text/event-stream`）。

**实测**：
```bash
curl -s -N -X POST http://127.0.0.1:8095/harness/agent/stream \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"s2","message":"用 query_weather 查杭州天气，一句话回答"}'
```
事件序列：`AGENT_START → MODEL_CALL_START → THINKING_BLOCK_* → TOOL_CALL_START(query_weather) → TOOL_RESULT_END(SUCCESS) → MODEL_CALL_START → TEXT_BLOCK_DELTA → AGENT_RESULT → AGENT_END → done`。

**易错点**：旧版 `stream(...)` 已弃用；`THINKING_BLOCK_DELTA` 是模型思考增量，与 `TEXT_BLOCK_DELTA`（正式回答增量）分开，教学时注意区分。

---

### 知识点 3：Middleware

**概念**：中间件是包裹推理循环的「洋葱模型」，`order` 越大越靠外。可在模型调用前后注入提示、记录审计、改写上下文。

**装配代码**：
- `middleware/LabAuditMiddleware`（order=20，外层）：记录每次模型调用轨迹到内存环形缓冲。
- `middleware/LabTimeHintMiddleware`（order=10，内层）：临时注入当前时间提示。
- builder 里 `.middleware(labAuditMiddleware).middleware(labTimeHintMiddleware)`，装配顺序与 order 共同决定洋葱层级。

**观察接口**：`GET /harness/middleware/trace` 导出洋葱链与调用轨迹；`GET /harness/harness/architecture` 的 `middlewares` 数组列出每个中间件的 class + order（含 Harness 自动装配的内部中间件）。

**实测**：先发一轮对话，再 `curl -s http://127.0.0.1:8095/harness/middleware/trace` 看审计记录。

**易错点**：order 决定层级而非注册顺序；Harness 会自动加入 WorkspaceContext / Compaction / Memory 等内部中间件，architecture 接口能看到完整链。

---

### 知识点 4：Model

**概念**：`OpenAIChatModel` 走 OpenAI 兼容 Chat Completions 协议，可对接本地 omlx / vLLM。`formatter` 负责把 AgentScope 的 `Msg` 列表翻译成 OpenAI 请求体。

**装配代码**（`labModel`）：
```java
OpenAIChatModel.builder()
    .apiKey(apiKey)                 // 配置项 → 环境变量 AGENTSCOPE_API_KEY，二者皆无拒绝启动
    .baseUrl(properties.getBaseUrl())
    .modelName(properties.getModelName())
    .stream(properties.isStream())
    .formatter(new OpenAIChatFormatter())
    .generateOptions(GenerateOptions.builder()
        .temperature(...).maxTokens(...)
        .parallelToolCalls(false)   // 学习演示串行调工具，便于观察每一步
        .build())
    .build();
```

**观察接口**：`GET /harness/model/info`（`ModelInfoVo`：baseUrl / modelName / stream / temperature / maxTokens）。

**易错点**：`parallelToolCalls(false)` 是教学选择，让工具逐个调用便于观察；生产可开并行。密钥绝不写入配置文件。

---

### 知识点 5：Permission System

**概念**：权限引擎按固定顺序判定每次工具调用：**deny 规则 → ask 规则 → 工具自检（含 EXPLORE 只读检查）→ allow 规则 → BYPASS 兜底 → 默认 ASK（DONT_ASK 模式下转 DENY）**。显式 ask/deny 规则优先于权限模式，BYPASS 也不能越过它们。

**装配代码**（`labPermissionAgent`）：
```java
PermissionContextState.builder()
    .mode(PermissionMode.DEFAULT)
    .addAllowRule("read_file", new PermissionRule("read_file", null, PermissionBehavior.ALLOW, "lab-config"))
    .addAskRule("write_file",  new PermissionRule("write_file",  null, PermissionBehavior.ASK,  "lab-config"))
    .addDenyRule("edit_file",  new PermissionRule("edit_file",  null, PermissionBehavior.DENY, "lab-config"))
    .build();
```
`ruleContent=null` 表示工具级规则（匹配该工具每次调用）。`execute` 刻意不配显式规则，走「模式默认决策」，用来观察模式差异：DEFAULT→ASK、EXPLORE→DENY、BYPASS→ALLOW、DONT_ASK→DENY。

**HITL 机制**（`service/LabHitlSession`，知识点 16 复用）：
1. ASK 命中 → 发 `RequireUserConfirmEvent`（含 `getReplyId()` 与 `getToolCalls()`），`streamEvents` 流正常完成（`collectList().block()` 可拿到全部事件）。
2. 待确认状态持久化在 AgentState（最后一条 ASSISTANT 消息的 `ToolUseBlock` state==`ASKING`）。
3. 恢复：构造 `UserMessage`，metadata 放 `Msg.METADATA_CONFIRM_RESULTS` → `List.of(new ConfirmResult(approved, originalToolUseBlock))`，以及 `METADATA_CONFIRM_REQUEST_REPLY_ID` → replyId。

**观察接口**：`/harness/permission/chat`、`/pending`、`/confirm`、`/mode`（GET/POST）、`/rules`。

**实测**：
```bash
# 1) 触发 write_file 确认
curl -s -X POST http://127.0.0.1:8095/harness/permission/chat \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"perm1","message":"把 hello 写进 note.txt"}'
# 返回 status=WAITING_CONFIRM + pendingTools（含 toolCallId）
# 2) 批准
curl -s -X POST http://127.0.0.1:8095/harness/permission/confirm \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"perm1","toolCallId":"<上一步的id>","approved":true}'
```

**易错点**：有待确认 ASKING 挂起时，对同一会话发起新对话会抛异常——需先 `/pending` 检查并 confirm。`edit_file` 在任何模式下都被 DENY。

---

### 知识点 6：Tool

**概念**：工具用 `@Tool` 注解声明，注册进 `Toolkit`；框架自动生成 JSON Schema 供模型理解参数。工具可分组、按需激活。

**装配代码**：`tool/LabTravelTools` 提供 `query_weather` / `calculate_budget` / `itinerary_template`；`toolkit.registerTool(labTravelTools)`。`service/LabToolService` 导出 Schema、直接调用、分组管理。

**观察接口**：`/harness/tools/schemas`、`/call`、`/groups`、`/groups/activate`。

**实测**：
```bash
curl -s http://127.0.0.1:8095/harness/tools/schemas
curl -s -X POST http://127.0.0.1:8095/harness/tools/call \
  -H 'Content-Type: application/json' \
  -d '{"toolName":"query_weather","arguments":{"city":"成都"}}'
```

**易错点**：直接 `/call` 绕过模型与权限引擎，用于单独验证工具逻辑；子 Agent 继承父工具时按白名单过滤（知识点 14）。

---

### 知识点 7：上下文与 AgentState

**概念**：`AgentState` 按 `(agentId, userId, sessionId)` 隔离，装着上下文消息列表、当前推理轮次、摘要、权限上下文、工具上下文、任务与计划模式上下文。`JsonFileAgentStateStore` 把它序列化成 JSON 文件，**重启后自动恢复**——这就是「关掉服务再打开，Agent 还记得上次聊了什么」的原理。

**装配代码**：`labStateStore = new JsonFileAgentStateStore(Path.of(stateDirectory))`；`service/LabAgentStateService` 提供 view / clear / stateFiles，`resolveAgent` 支持 core / permission / harness / orchestrator / planner / bare。

**观察接口**：`/harness/state/view?agent=harness&userId=...&sessionId=...`、`/clear`、`/files`。

**实测**：
```bash
curl -s "http://127.0.0.1:8095/harness/state/view?agent=harness&sessionId=s1"
curl -s http://127.0.0.1:8095/harness/state/files   # 看状态落在哪些 JSON 文件
```

**易错点**：压缩摘要不在 `AgentState.summary` 字段，而是上下文里一条名为 `__compaction_summary__` 的特殊消息（见知识点 9）。

---

## 第二板块：Harness

### 知识点 8：Harness 架构

**概念**：`HarnessAgent` = ReActAgent 内核 + 中间件链 + 工具面 + 工作区 + 状态存储 + 一组能力开关。architecture 接口把内部装配「摊开」，对照代码理解 Harness 到底包装了什么。

**观察接口**：`GET /harness/harness/architecture`（`LabHarnessAgentService.architecture()`）导出 kernel / middlewares / tools / workspace / stateStore / features / agents。

**实测**：
```bash
curl -s http://127.0.0.1:8095/harness/harness/architecture
```
`features` 逐项标注每个能力「开启 / 本 Agent 关闭（由哪个 Agent 演示）」，与装配代码一一对应；`agents` 列出学习台全部 Agent 与 Channel 网关。

---

### 知识点 9：上下文压缩

**概念**：消息数达到阈值就用模型把旧历史总结成摘要，只保留最近 N 条原文，控制上下文长度。

**装配代码**（`labHarnessAgent`）：
```java
CompactionConfig.builder()
    .triggerMessages(8)   // COMPACTION_TRIGGER_MESSAGES，默认 50，演示调小
    .keepMessages(4)      // COMPACTION_KEEP_MESSAGES，默认 20
    .keepTokens(0)        // 0 表示按消息条数保留，不走动态 token 预算
    .summaryPrompt(LabPrompts.COMPACTION_SUMMARY)
    .model(labModel)
    .build();
```

**观察接口**：`GET /harness/harness/compaction?sessionId=...`（`CompactionStatusVo`：triggerMessages / keepMessages / messageCount / compacted / summary）。

**实测**：对同一 sessionId 连续聊 8 轮以上，再查 compaction：`summary` 出现、`messageCount` 回落，即压缩发生。摘要取自上下文里 `__compaction_summary__` 消息。

**易错点**：压缩摘要不是 `AgentState.summary` 字段；`keepTokens(0)` 与 `keepMessages` 是两种保留策略，演示用条数更直观。

---

### 知识点 10：工作区 Workspace

**概念**：工作区是「事实来源」目录，`AGENTS.md` 是说明书，`WorkspaceContextMiddleware` 把它注入系统提示。业务文件按用户隔离存放。

**装配代码**：`prepareWorkspace(Path, title, desc)` 创建目录并写 AGENTS.md；builder `.workspace(workspace).filesystem(...)`。`service/LabWorkspaceService` 导出文件树与 AGENTS.md。

**观察接口**：`/harness/workspace/tree`、`/agents-md`。

**实测**：
```bash
curl -s http://127.0.0.1:8095/harness/workspace/agents-md
curl -s http://127.0.0.1:8095/harness/workspace/tree
```

---

### 知识点 11：记忆 Memory

**概念**：两层长期记忆——每轮结束抽取用户稳定事实写入 `memory/` 每日日志（flush），再整理进 `MEMORY.md`（consolidation）；同时提供 `memory_save / memory_search / memory_get` 工具。同一用户跨会话共享记忆。

**装配代码**（`labHarnessAgent`）：
```java
MemoryConfig.builder()
    .flushPrompt(LabPrompts.MEMORY_FLUSH)
    .consolidationPrompt(LabPrompts.MEMORY_CONSOLIDATION)  // 必须恰好含两个 %d（token/字符上限）
    .flushTrigger(MemoryConfig.FlushTrigger.always())      // 每轮都抽取（默认有节流）
    .consolidationMinGap(Duration.ofSeconds(1))            // 默认 30 分钟，演示调成 1 秒
    .build();
```

**观察接口**：`/harness/memory/files`、`/harness/memory/content`。

**实测**：聊几轮透露稳定偏好（如「我不吃辣」），再查 memory/content 看 MEMORY.md 整理结果。

**易错点**：consolidationPrompt 必须恰好两个 `%d`，否则框架填充报错；flushTrigger(always) 与 consolidationMinGap 调小是为演示，生产用默认节流。

---

### 知识点 12：文件系统 Filesystem

**概念**：三种形态对上层 `read_file / write_file / execute` 工具**完全透明**：
- `LocalFilesystemSpec`：本地目录，`.mode(LocalFsMode.SANDBOXED|ROOTED|UNRESTRICTED)` + `.isolationScope(USER|GLOBAL)`。
- `RemoteFilesystemSpec(BaseStore)`：远程存储，演示用 `InMemoryStore`（重启即清空）。
- `DockerFilesystemSpec`：容器内执行（知识点 13）。

`IsolationScope.USER` 按用户子目录隔离，`GLOBAL` 所有用户共享同一份文件。

**装配代码**：
- `labHarnessAgent`：Local + SANDBOXED + USER（alice 写的文件 bob 读不到）。
- `labSharedAgent`：`new RemoteFilesystemSpec(new InMemoryStore()).isolationScope(GLOBAL)`（alice 写 bob 能读）。

**关键契约**：`RemoteFilesystemSpec` 要求**非本地** AgentStateStore，否则 `build()` 抛 `IllegalStateException`。单机演示用 `state/LabSharedStateStore`（实现 `AgentStateStore`，全部方法委托给 `JsonFileAgentStateStore`）满足契约；生产用 `RedisAgentStateStore`。

**观察接口**：`/harness/filesystem/info`（三形态对照）、`/harness/filesystem/chat`（`agent=harness|shared|sandbox`）。

**实测**：
```bash
# 共享：alice 写 team-plan.md
curl -s -X POST http://127.0.0.1:8095/harness/filesystem/chat -H 'Content-Type: application/json' \
  -d '{"agent":"shared","userId":"alice","sessionId":"sh1","message":"把团队计划写进 team-plan.md"}'
# bob 读同一文件 → 能读到（GLOBAL）
curl -s -X POST http://127.0.0.1:8095/harness/filesystem/chat -H 'Content-Type: application/json' \
  -d '{"agent":"shared","userId":"bob","sessionId":"sh2","message":"读 team-plan.md"}'
# 本地：alice 写 notes.md，bob 读 → 不存在（USER 隔离）
```

**SANDBOXED 越界防护实测**：绝对路径 `/etc/passwd` 被解析进工作区 → 「File not found」；`../../` 遍历 → 「Path traversal not allowed」。

**易错点**：`DockerFilesystemSpec.isolationScope()` 定义在父类 `SandboxFilesystemSpec`，返回父类型，**不能链式** `.image().isolationScope()`，须单独一行调用。

---

### 知识点 13：沙箱 Sandbox

**概念**：`DockerFilesystemSpec` 把文件与 shell 操作全部放进 Docker 容器。`DockerSandbox` 底层用 `docker` CLI（ProcessBuilder 继承环境变量），所以 `DOCKER_HOST=ssh://root@<服务器>` 即可用远程 Docker，无需 Java Docker 客户端依赖。默认 workspaceRoot=/workspace，network=none。

**装配代码**（`labSandboxAgent`，`@ConditionalOnProperty sandbox-enabled=true`）：
```java
DockerFilesystemSpec filesystem = new DockerFilesystemSpec().image(properties.getSandboxImage());
filesystem.isolationScope(IsolationScope.USER);   // 父类方法，单独一行
```

**观察接口**：`GET /harness/sandbox/info`（enabled / image / dockerHost / agentReady / notes）。

**实测**（开启沙箱后）：
```bash
curl -s -X POST http://127.0.0.1:8095/harness/filesystem/chat -H 'Content-Type: application/json' \
  -d '{"agent":"sandbox","userId":"alice","sessionId":"sb1","message":"执行 uname -a 和 cat /etc/os-release"}'
```
返回真实容器内核（如 `Linux ... aarch64 GNU/Linux`）与 `Ubuntu 22.04.5 LTS`，证明命令在远程容器内执行。

**易错点**：工作区投影**单向**（宿主机 → 容器），默认只投影 AGENTS.md / skills / subagents / knowledge / .skills-cache 等说明资产；容器内写的业务文件默认不回传宿主机。沙箱用本地状态存储只告警（允许），远程文件系统才强制分布式存储。

---

### 知识点 14：子 Agent Subagent

**概念**：`SubagentDeclaration` 描述子 Agent 身份与能力，父 Agent 通过 `.subagent(decl)` 注册后自动获得 `agent_spawn / agent_send / agent_list / task_output / task_list / task_cancel / wait_async_results` 工具，可同步或后台派发子任务。

**装配代码**：
```java
SubagentDeclaration.builder()
    .name("weather-researcher")
    .description("天气研究员：只继承 query_weather 工具")
    .inlineAgentsBody(LabPrompts.SUBAGENT_WEATHER)   // 直接作系统提示词
    .mode(SubagentDeclaration.Mode.SUBAGENT)         // 只能被派发，不能当主入口
    .tools(List.of("query_weather"))                 // 继承父工具的白名单
    .build();                                        // 不设 model → 继承父模型
```
`labOrchestratorAgent` 注册 weather-researcher + budget-analyst，父 Agent 必须注册 `LabTravelTools`，子 Agent 才能按白名单继承到工具。

**观察接口**：`/harness/orchestrator/subagents`、`/tools`、`/chat`。

**实测**：
```bash
curl -s -X POST http://127.0.0.1:8095/harness/orchestrator/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"orch1","message":"派子 Agent 查成都天气并算两人三日游预算，最后汇总"}'
```
父 Agent 用 `agent_spawn` 派发两个子 Agent，各自调继承工具完成后返回，父 Agent 汇总（天气多云转阴 18~24℃、预算约 2700 元）。

**易错点**：`tools` 是**继承白名单**而非新增工具——子 Agent 从父继承再过滤；`inlineAgentsBody / workspace / url` 三者互斥；编排需要更多迭代轮次（maxIters=12）。

---

### 知识点 15：技能 Skill

**概念**：技能是 `skills/<name>/SKILL.md`，YAML frontmatter（name / description）+ Markdown 正文，由 `WorkspaceSkillRepository` glob 发现。模型用 `load_skill_through_path(skillId, path="SKILL.md")` 按需加载正文。

**装配代码**：`seedSkill(workspace, "travel-planning", LabPrompts.TRAVEL_PLANNING_SKILL)` 预置技能；builder `.skillsEnabled(true).disableDynamicSkills()`（保留默认工作区技能发现，只用静态技能）。

**观察接口**：`GET /harness/orchestrator/skills`（框架实际发现的技能，按名字去重）。

**实测**：
```bash
curl -s http://127.0.0.1:8095/harness/orchestrator/skills
curl -s -X POST http://127.0.0.1:8095/harness/orchestrator/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"skill1","message":"加载 travel-planning 技能，帮我排杭州两日游"}'
```
模型加载技能后按 6 步方法论排行程。

**易错点**：`getSkillRepositories()` 可能返回多个仓库发现同一技能，导出需按名字去重；加载工具名是 `load_skill_through_path`，参数 `path="SKILL.md"`。

---

### 知识点 16：计划模式 Plan Mode

**概念**：`enablePlanMode()` 打开计划模式，获得 `plan_enter / plan_write / plan_exit / todo_write` 工具。两阶段：
- **PLAN**：只允许读类工具与计划控制工具，写业务文件 / 执行命令被合成 DENIED 拦截。
- **plan_exit**：`checkPermissions` 恒返回 ASK，触发与权限系统相同的 HITL；用户批准后进入 **BUILD** 阶段写文件，拒绝则留在 PLAN 继续修改。

**装配代码**：`labPlannerAgent` `.enablePlanMode()`，打开文件工具（BUILD 要落文件），关闭子 Agent / 技能 / 记忆 / 压缩以聚焦。`service/LabPlanService` 复用 `LabHitlSession`，`phase()` 用 `HarnessAgent.isPlanModeActive(userId, sessionId)` 判断阶段。

**观察接口**：`/harness/planner/chat`、`/pending`、`/confirm`、`/phase`。

**实测**：
```bash
# 1) 进入 PLAN，plan_write 后 plan_exit 命中确认
curl -s -X POST http://127.0.0.1:8095/harness/planner/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"plan1","message":"帮我规划成都两日游，先出计划，立即 plan_write 再 plan_exit"}'
# 返回 WAITING_CONFIRM；GET /phase → planModeActive=true
# 2) 批准 → BUILD 写文件
curl -s -X POST http://127.0.0.1:8095/harness/planner/confirm -H 'Content-Type: application/json' \
  -d '{"sessionId":"plan1","toolCallId":"<id>","approved":true}'
# GET /phase → planModeActive=false；工作区出现 itinerary.md / day1.md ...
```
拒绝（approved=false）则留在 PLAN，模型询问修改意见。

**易错点**：本地小模型可能进入 PLAN 后过早停止（只说「我来制定计划」却不调 plan_write/plan_exit），需追问明确要求立即写计划并退出——属模型行为而非代码缺陷。

---

### 知识点 17：Channel / Gateway

**概念**：`GatewayBootstrap` 把已构建好的 Agent 注册进网关并指定主 Agent，统一管理会话身份、路由、出站投递与子 Agent 暴露。`ChatUiChannel` 是「无外部传输」的直连通道：程序化提交消息、反应式拿回回复，适合内嵌 Web Chat / CLI。

**装配代码**：
```java
GatewayBootstrap.builder()
    .agent("main", labHarnessAgent)   // 复用第 3 步的全能力 Agent，不重建模型
    .mainAgent("main")
    .build();                          // 只要求至少一个 Agent，预构建 Agent 无需再配模型
// ...
labGateway.chatUiChannel();            // 默认 DmScope.MAIN，预接线到网关，无需 start()
```

**路由身份**：`SendOptions.of(userId, sessionId)` 用业务标识直接表达路由意图——userId 决定命名空间隔离，sessionId 决定会话，无需理解 DmScope 归并规则。`send(...)` 返回 `Mono<Msg>`，`sendStream(...)` 返回 `Flux<AgentEvent>`，`pollOutbound()` 取出网关缓冲的主动出站消息。

**观察接口**：`/harness/channel/info`、`/chat`、`/stream`、`/outbound`。

**实测**：
```bash
curl -s http://127.0.0.1:8095/harness/channel/info
# {"channelId":"chatui","mainAgentId":"main","mainAgentName":"lab-harness","dmScope":"MAIN",...}
curl -s -X POST http://127.0.0.1:8095/harness/channel/chat -H 'Content-Type: application/json' \
  -d '{"userId":"channel-user","sessionId":"channel-demo-1","message":"用 query_weather 查成都天气"}'
```
通道对话与直连 `/harness/harness/chat` 用同一 (userId, sessionId) 时**共享 AgentState**：先经通道查成都天气，再直连问「刚才查的哪个城市」→ 答「成都」，证明网关路由到同一个 lab-harness。`/stream` 事件序列与直连一致；`/outbound` 同步对话通常为空（队列承载子 Agent 暴露 / 主动推送等非本轮请求-响应的投递）。

**易错点**：`start()/stop()` 只用于 Slack / Telegram 等外部通道，ChatUi 无需 start；`build()` 至少注册一个 Agent；同步回复由 send 直接返回，不进出站队列。

---

## 全链路串联建议

按编号 1→17 逐项跑一遍后，可用一条主线串联全部能力：

1. `/harness/agent/stream` 看事件流（1/2）→ `/harness/middleware/trace` 看洋葱链（3）。
2. `/harness/permission/chat` + `/confirm` 体验 HITL（5），`/harness/state/view` 看 ASKING 挂起状态（7）。
3. `/harness/harness/chat` 多轮触发压缩（9），`/harness/memory/content` 看记忆（11）。
4. `/harness/filesystem/chat` 对照 local / shared / sandbox 三形态（12/13）。
5. `/harness/orchestrator/chat` 派子 Agent + 加载技能（14/15）。
6. `/harness/planner/chat` + `/confirm` 走 PLAN→BUILD（16）。
7. `/harness/channel/chat` 经网关回到同一个 lab-harness（17），验证上下文共享。

这条主线覆盖全部 17 个知识点，且每一步都有可观察的接口输出，便于反复实验与断点调试。