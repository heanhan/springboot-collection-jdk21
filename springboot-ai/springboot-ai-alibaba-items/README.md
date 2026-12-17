# springboot-ai-alibaba-items

面向有 JDK 8 经验的 Java 开发者的 Spring AI Alibaba（SAA）2.1.0.1 学习项目。示例统一使用显式 Java 写法（不依赖 Lombok）和中文注释，覆盖 DashScope 对话、SSE 流式输出、参数覆盖、结构化输出、工具调用、Session 会话记忆、ReactAgent，以及一个可运行的中医多智能体小系统（Skills + 工具 + StateGraph 分诊编排）。

## 1. 模块结构与版本

```text
springboot-ai-alibaba-items
├── pom.xml                          聚合 + 父 POM，继承 spring-boot-starter-parent:4.2.0
├── springboot-ai-alibaba-hello      DashScope 基础能力示例（端口 8080）
└── springboot-ai-alibaba-tcm        中医多智能体示例（端口 8091）
```

| 项目 | 版本 / 说明 |
|---|---|
| Java | 源码按 JDK 21 编译，运行环境 JDK 21 或更高 |
| Spring Boot | 4.2.0 |
| Spring AI | 2.1.0 |
| Spring AI Alibaba | 2.1.0.1 |
| Web | Spring MVC（`spring-boot-starter-webmvc`）+ Tomcat 11 |
| 模型提供方 | hello：DashScope 原生协议；tcm：OpenAI 兼容协议 |
| 默认端口 | hello `8080`，tcm `8091` |

版本对应关系：SAA 2.1.0.1 ↔ Spring AI 2.1.0 ↔ Spring Boot 4.2.0，三者必须成套升级，不能只改其中一个。

### 1.1 与仓库内 Spring Boot 3.5 技术线隔离

聚合模块 `springboot-ai-alibaba-items/pom.xml` 直接继承 `spring-boot-starter-parent:4.2.0`，并用 `<relativePath/>` 断开与仓库根 POM（Boot 3.5.16）的父子关系，同时重新声明：

```xml
<groupId>com.example</groupId>
<artifactId>springboot-ai-alibaba-items</artifactId>
<version>1.0</version>
```

这样它仍然是 `springboot-ai` 的子模块，但 hello / tcm 解析到的是 Boot 4.2.0 + Spring AI 2.1.0 的依赖树，不会污染根工程。构建时必须使用模块自己的 POM：

```bash
mvn -f springboot-ai/springboot-ai-alibaba-items/pom.xml clean package -DskipTests
```

### 1.2 三个 BOM 的分工

2.1.0.1 把依赖拆到了三个 BOM，`dependencyManagement` 中按 `import` 引入：

| BOM | 管理内容 |
|---|---|
| `org.springframework.ai:spring-ai-bom:2.1.0` | Spring AI 核心、Session、OpenAI / MCP 等 |
| `com.alibaba.cloud.ai:spring-ai-alibaba-bom:2.1.0.1` | `spring-ai-alibaba-agent-framework`、`spring-ai-alibaba-graph-core` |
| `com.alibaba.cloud.ai:spring-ai-alibaba-extensions-bom:2.1.0.1` | `spring-ai-alibaba-starter-dashscope`、`spring-ai-alibaba-dashscope` 等扩展 |

有一个容易踩的坑：`extensions-bom` 在 `dependencyManagement` 里把 `spring-ai-alibaba-dashscope` 标成了 `<optional>true</optional>`，这个 optional 会沿传递依赖生效，导致只引 `spring-ai-alibaba-starter-dashscope` 时自动配置找不到 `DashScopeApi` / `DashScopeChatModel`，启动报缺少 `ChatModel` Bean。解决办法是在 hello 的 `pom.xml` 里显式再声明一次 `spring-ai-alibaba-dashscope`（版本仍由 BOM 管理，不写 `<version>`）。

## 2. springboot-ai-alibaba-hello

### 2.1 启动

百炼 API Key 不写进配置文件。`DashScopeConnectionUtils` 在 `spring.ai.dashscope.api-key` 缺失时会自动读取环境变量 `AI_DASHSCOPE_API_KEY`，启动前在当前终端导出即可（真实 Key 只存在于运行时环境，不写入配置、文档或 Git）：

```bash
cd /Users/zhaojh/IdeaProjects/jdk21_projects/maven_projects/springboot-collection-jdk21
mvn -f springboot-ai/springboot-ai-alibaba-items/pom.xml clean package -DskipTests
export AI_DASHSCOPE_API_KEY
java -jar springboot-ai/springboot-ai-alibaba-items/springboot-ai-alibaba-hello/target/springboot-ai-alibaba-hello.jar
```

`application.yml` 关键配置：

```yaml
spring:
  ai:
    model:
      chat: dashscope
      embedding: none
    dashscope:
      chat:
        model: qwen-plus
```

- `spring.ai.model.chat` 用来显式选择对话模型提供方，`dashscope` 也是缺省值；`spring.ai.model.embedding: none` 关闭 Embedding 自动配置。
- 2.1.0.1 的 DashScope 配置参数扁平绑定在 `spring.ai.dashscope.chat.*` 下（不再是旧版的 `spring.ai.dashscope.chat.options.*`）。
- 如果要用本地 mock 或代理做离线联调，可以启动时覆盖地址：`--spring.ai.dashscope.base-url=http://127.0.0.1:8000`。

### 2.2 接口清单

| 接口 | 方法 | 能力 | 重点类 / 方法 |
|---|---|---|---|
| `/ai/chat` | GET | 最简同步对话 | `ChatClient.prompt().user(...).call().content()` |
| `/ai/stream` | GET | SSE 流式输出 | `.stream().content()` + `SseEmitter` |
| `/ai/options` | POST | 请求级覆盖温度与 Token 上限 | `chatModel.getOptions().mutate()` + `.options(builder)` |
| `/ai/structured` | POST | 结构化输出自动转 POJO | `.call().entity(StructuredAnswerVo.class)` |
| `/ai/tool` | GET | `@Tool` 注解工具调用 | `@Tool` / `@ToolParam` / `.tools(orderQueryTools)` |
| `/ai/session/chat` | POST | Session 多轮会话记忆 | `SessionAdvisors.session(sessionId)` + `EventFilter.lastN(20)` |
| `/ai/agent` | GET | ReactAgent + `FunctionToolCallback` | `ReactAgent.builder()` / `agent.call()` |

### 2.3 调用示例

```bash
# 1. 普通对话
curl -G --data-urlencode "message=你好" http://127.0.0.1:8080/ai/chat

# 2. 流式输出（边收边看）
curl -N -G --data-urlencode "message=用三句话介绍杭州" http://127.0.0.1:8080/ai/stream

# 3. 覆盖模型参数
curl -X POST http://127.0.0.1:8080/ai/options \
  -H 'Content-Type: application/json' \
  -d '{"message":"介绍一下西湖"}'

# 4. 结构化输出
curl -X POST http://127.0.0.1:8080/ai/structured \
  -H 'Content-Type: application/json' \
  -d '{"message":"介绍一下杭州"}'

# 5. @Tool 工具调用（A1001 / A1002 / A1003 为内存模拟订单）
curl -G --data-urlencode "orderId=A1001" http://127.0.0.1:8080/ai/tool

# 6. 多轮会话：同一 sessionId 的第二次请求会带上历史
curl -X POST http://127.0.0.1:8080/ai/session/chat \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"demo-1","message":"我叫小明"}'
curl -X POST http://127.0.0.1:8080/ai/session/chat \
  -H 'Content-Type: application/json' \
  -d '{"sessionId":"demo-1","message":"我叫什么？"}'

# 7. ReactAgent 入门
curl -G --data-urlencode "message=帮我查一下订单 A1002 的状态" http://127.0.0.1:8080/ai/agent
```

### 2.4 代码要点

1. **普通对话与流式输出**（`controller/ChatController.java`）：由 DashScope starter 自动装配的 `ChatClient.Builder` 构建 `ChatClient`；流式接口用 `SseEmitter(0L)` 订阅 `Flux<String>`，每个片段发一个 `data:` 事件。
2. **参数覆盖**（`/ai/options`）：Spring AI 2.1 的请求级 options 不会自动与模型默认 options 合并，所以先从 `chatModel.getOptions()` 取到 `DashScopeChatOptions`，再 `mutate()` 克隆修改。另外 `.options(...)` 接收的是 **Builder**（`DashScopeChatOptions.Builder`），不是构建好的 `DashScopeChatOptions` 对象。
3. **结构化输出**（`/ai/structured`）：系统提示要求输出 JSON，`.call().entity(StructuredAnswerVo.class)` 完成反序列化，对应 VO 为 `title`、`summary`、`keyPoints`。
4. **工具调用**（`tool/OrderQueryTools.java`）：`@Tool(name = "query_order_status", description = "...")` 声明工具，参数用 `@ToolParam` 描述。模型根据工具描述决定调用，Service 执行方法后把返回值再发回模型生成最终回答。
5. **Session 记忆**（`config/SessionConfiguration.java`）：Spring AI 2.1 用 Session 系列替代已弃用的 `ChatMemory`：
   - `InMemorySessionRepository` 保存会话事件；
   - `DefaultSessionService` 设置默认 TTL（7 天）；
   - `SessionAdvisors.builder(sessionService).memory(m -> m.eventFilter(EventFilter.lastN(20))).build()` 控制注入历史；
   - 每次请求用 `.advisors(SessionAdvisors.session(sessionId))` 指定会话 ID。系统提示词由每次请求传入，不写入 Session。
6. **ReactAgent**（`service/AgentDemoService.java`）：用 `FunctionToolCallback.builder("query_order_status", function).description(...).inputType(OrderQueryRequest.class).build()` 包装普通函数为工具回调，再交给 `ReactAgent.builder().model(chatModel).systemPrompt(...).tools(callback).build()`。`agent.call(message)` 返回 `AssistantMessage`，取 `getText()`。

## 3. springboot-ai-alibaba-tcm

### 3.1 业务与架构

中医问诊多智能体示例，把 `src/main/resources/agents` 下已有的静态资产装配成可运行流程：

| 类 / 资源 | 作用 |
|---|---|
| `agents/doctor_zhang/SOUL.md` | 张仲景角色设定与诊疗哲学，拼进系统提示 |
| `agents/doctor_zhang/SKILL.md` | 技能说明（六经辨证 SOP、触发词、引用资料），由技能注册表加载 |
| `agents/common/four-diagnosis-sop.md` | 四诊 SOP，拼进系统提示 |
| `agents/common/danger-signs.md` | 危险信号识别与转诊标准，急诊分支直接读取 |
| `service/TcmTriageService.java` | 纯规则分诊：命中危险信号关键词返回 `emergency`，否则 `specialist` |
| `service/TcmTools.java` | 4 个中医工具：`herb_interaction_check`、`prescription_assist`、`find_similar_cases`、`read_reference` |
| `service/TcmDoctorAgentService.java` | 组装张仲景 `ReactAgent`：系统提示 + Skills Hook + 工具 + `MemorySaver` |
| `service/TcmConsultGraphService.java` | `StateGraph` 编排：`START -> triage -> emergency / doctor -> END` |
| `controller/TcmController.java` | REST 接口：Agent 信息、技能、工具、Mermaid 图、发起问诊 |

编排图结构：

```text
START -> triage --(emergency)--> emergency -> END
               --(specialist)--> doctor    -> END
```

- `triage` 节点只做规则判断，命中危险信号（如胸痛、呼吸困难、昏迷、大出血等）直接走 `emergency`，返回急诊提示与危险信号清单，**不调用大模型**。
- 未命中危险信号走 `doctor` 节点，调用张仲景 ReactAgent 完成辨证与开方建议；开方前系统提示要求先调用 `herb_interaction_check` 校验配伍禁忌。
- 两个分支都附带统一免责声明 `TcmDoctorAgentService.DISCLAIMER`。

### 3.2 配置与启动

tcm 使用 OpenAI 兼容协议连接本地模型服务（与同仓库 `springboot-spring-ai` 一致）：

```yaml
server:
  port: 8091

spring:
  ai:
    model:
      chat: openai
      embedding: none
    openai:
      base-url: http://127.0.0.1:8000/v1
      api-key: local-model
      timeout: 120s
      max-retries: 1
      chat:
        model: Qwen3.6-35B-A3B-5bit
```

- `base-url` 必须保留 `/v1`，否则 OpenAI 客户端会请求错误路径。
- `api-key: local-model` 只是满足 OpenAI 客户端非空参数校验的本地占位值，本地服务不校验；真实云端凭据由部署平台注入，不写入配置文件。
- 本地服务需要同时支持工具调用（tool calling）；若只有普通对话能力，问诊仍可返回但不会触发工具。

启动：

```bash
mvn -f springboot-ai/springboot-ai-alibaba-items/pom.xml clean package -DskipTests
java -jar springboot-ai/springboot-ai-alibaba-items/springboot-ai-alibaba-tcm/target/springboot-ai-alibaba-tcm.jar
```

### 3.3 接口清单与调用示例

| 接口 | 方法 | 用途 |
|---|---|---|
| `/tcm/agents` | GET | 查看专家 Agent 静态配置信息 |
| `/tcm/skills` | GET | 查看已加载的技能（`doctor-zhang`） |
| `/tcm/tools` | GET | 查看已注册的中医领域工具 |
| `/tcm/graph` | GET | 导出 StateGraph 的 Mermaid 文本 |
| `/tcm/consult` | POST | 发起问诊，自动分诊（急诊 / 专家） |

```bash
curl http://127.0.0.1:8091/tcm/agents
curl http://127.0.0.1:8091/tcm/skills
curl http://127.0.0.1:8091/tcm/tools
curl http://127.0.0.1:8091/tcm/graph

# 命中危险信号：直接走急诊分支，不调用模型
curl -X POST http://127.0.0.1:8091/tcm/consult \
  -H 'Content-Type: application/json' \
  -d '{"message":"我胸痛得厉害，还呼吸困难","threadId":"demo-emergency"}'

# 普通症状：走张仲景 Agent（同一 threadId 复用多轮记忆）
curl -X POST http://127.0.0.1:8091/tcm/consult \
  -H 'Content-Type: application/json' \
  -d '{"message":"最近怕冷、头痛、鼻塞流清涕，帮我看看","threadId":"demo-1"}'
```

响应字段：`threadId`、`route`（`emergency` / `specialist`）、`handler`（`emergency_triage` / `doctor_zhang`）、`answer`、`disclaimer`。

### 3.4 关键实现说明

1. **ReactAgent 装配**（`TcmDoctorAgentService`）：
   - 系统提示 = `SOUL.md` + 四诊 SOP + 危险信号 + 工具使用约束 + 免责声明要求；
   - `.tools(ToolCallbacks.from(tcmTools))` 注册 `@Tool` 方法；
   - `.hooks(new Hook[]{skillsAgentHook})` 注入 `SkillsAgentHook`：把技能列表写进系统提示，并注册 `read_skill` 等技能工具（渐进式披露：模型先看技能名和描述，需要时再读取 SKILL.md 全文）；
   - `.saver(new MemorySaver())` + `RunnableConfig.builder().threadId(threadId)` 保存同会话多轮状态；
   - `.outputKey("diagnosis")` 指定输出键。
2. **技能加载**：优先 `ClasspathSkillRegistry.builder().classpathPath("agents").build()`，要求技能目录下存在 `SKILL.md` 且 frontmatter 含 `name`、`description`。Spring Boot 4 的 `java -jar` 使用嵌套 jar URL（`jar:nested:...`），SAA 2.1.0.1 的 `ClasspathSkillRegistry` 只识别 `file:` / `jar:file:`，在嵌套 jar 下扫描结果为空；因此代码在扫描为空时会回退：把 `doctor_zhang/SKILL.md` 解压到临时目录，用 `FileSystemSkillRegistry` 加载。在 IDE 或 `mvn spring-boot:run`（目录形式 classpath）下则直接走 `ClasspathSkillRegistry`。
3. **StateGraph**（`TcmConsultGraphService`）：
   - `KeyStrategy.builder().addStrategy("input", KeyStrategy.REPLACE)...build()` 定义状态字段策略；
   - 节点用 `AsyncNodeAction.node_async(state -> Map)` 返回状态增量；
   - 条件边用 `AsyncEdgeAction.edge_async(state -> state.value("route", String.class)...)` + `addConditionalEdges` 按 `route` 分流；
   - `compiledGraph.invoke(input)` 返回 `Optional<OverAllState>`，从中取回各字段组装 `ConsultVo`；
   - `compiledGraph.getGraph(GraphRepresentation.Type.MERMAID).content()` 导出 Mermaid。

## 4. 建议的源码阅读顺序

hello：

1. `springboot-ai-alibaba-hello/src/main/resources/application.yml`
2. `controller/ChatController.java`
3. `config/SessionConfiguration.java`
4. `tool/OrderQueryTools.java`
5. `service/AgentDemoService.java`
6. `pom.xml`（BOM、`spring-ai-alibaba-dashscope` 显式依赖、boot repackage 配置）

tcm：

1. `springboot-ai-alibaba-tcm/src/main/resources/application.yml` 与 `agents/` 下的 Markdown
2. `service/TcmTriageService.java`
3. `service/TcmTools.java`
4. `service/TcmDoctorAgentService.java`
5. `service/TcmConsultGraphService.java`
6. `controller/TcmController.java`
7. `docs/technical-requirements.md`（完整企业级需求设计，远超当前示例范围）

## 5. 踩坑记录

| 现象 | 原因 | 解决 |
|---|---|---|
| 启动报找不到 `ChatModel` Bean | `extensions-bom` 把 `spring-ai-alibaba-dashscope` 标为 optional，传递依赖被跳过 | hello 显式声明 `spring-ai-alibaba-dashscope` |
| 找不到 getter/setter | Boot 4.2 + compiler 3.16 下 Lombok 注解处理未生效 | 模型类写显式 getter/setter，不依赖 Lombok |
| 启动找不到 Web MVC 自动配置 | Boot 4 拆分 starter | 使用 `spring-boot-starter-webmvc` |
| `.options(options)` 编译不通过 | 参数要求 `ChatOptions.Builder` | 传 `defaultOptions.mutate().temperature(...)` 这个 Builder |
| `java -jar` 后 `/tcm/skills` 为空 | 嵌套 jar URL 不被 `ClasspathSkillRegistry` 识别 | 回退解压到临时目录用 `FileSystemSkillRegistry` |
| 配置中出现 `${...}` | 违反仓库约定，且可能泄露默认凭据 | 配置文件只写明确值；DashScope Key 用环境变量 `AI_DASHSCOPE_API_KEY` 运行时注入 |

## 6. 验证记录与边界

2026-12-17 使用本地临时 Mock 模型服务（同时实现 DashScope 原生协议与 OpenAI 兼容协议，不提交仓库）完成端到端验证：

- `mvn -f springboot-ai/springboot-ai-alibaba-items/pom.xml clean package -DskipTests` 构建成功，未新增测试代码。
- hello 启动成功，`/ai/chat`、`/ai/stream`（分片 SSE）、`/ai/options`（返回 `temperature=0.2`、`maxTokens=200`）、`/ai/structured`（映射为 `title/summary/keyPoints`）、`/ai/tool`（触发 `query_order_status` 并返回订单状态）、`/ai/session/chat`（第二轮请求携带了第一轮历史）、`/ai/agent`（ReactAgent 调用 `query_order_status`）全部正常。
- tcm 启动成功，`/tcm/agents`、`/tcm/skills`（返回 `doctor-zhang`）、`/tcm/tools`（4 个中医工具）、`/tcm/graph`（Mermaid 包含 triage/emergency/doctor 与条件边）正常；`/tcm/consult` 危险信号走 `emergency_triage` 且不请求模型，普通症状走 `doctor_zhang` 并触发 `herb_interaction_check` 返回配伍风险；同一 `threadId` 第二轮请求携带上一轮历史。
- 说明：以上联调使用的是本地 Mock 模型服务，尚未使用真实百炼 Key 或真实本地大模型验证回答质量；接入真实模型后提示词与工具调用效果会有差异。

学习项目边界：数据均为内存模拟（订单、中药配伍、证型方剂、医案资料），不构成医疗建议；未做鉴权、限流、持久化会话、真实 MCP 服务与生产级密钥管理。
