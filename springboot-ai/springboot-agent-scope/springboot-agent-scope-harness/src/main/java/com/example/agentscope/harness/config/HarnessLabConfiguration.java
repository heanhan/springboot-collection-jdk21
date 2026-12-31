package com.example.agentscope.harness.config;

import com.example.agentscope.harness.agent.LabPrompts;
import com.example.agentscope.harness.state.LabSharedStateStore;
import com.example.agentscope.harness.middleware.LabAuditMiddleware;
import com.example.agentscope.harness.middleware.LabTimeHintMiddleware;
import com.example.agentscope.harness.tool.LabTravelTools;
import io.agentscope.core.ReActAgent;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.permission.PermissionBehavior;
import io.agentscope.core.permission.PermissionContextState;
import io.agentscope.core.permission.PermissionMode;
import io.agentscope.core.permission.PermissionRule;
import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.state.JsonFileAgentStateStore;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.extensions.model.openai.OpenAIChatModel;
import io.agentscope.extensions.model.openai.formatter.OpenAIChatFormatter;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.IsolationScope;
import io.agentscope.harness.agent.filesystem.remote.store.InMemoryStore;
import io.agentscope.harness.agent.filesystem.spec.LocalFilesystemSpec;
import io.agentscope.harness.agent.filesystem.spec.RemoteFilesystemSpec;
import io.agentscope.harness.agent.gateway.GatewayBootstrap;
import io.agentscope.harness.agent.gateway.channel.chatui.ChatUiChannel;
import io.agentscope.harness.agent.memory.MemoryConfig;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;
import io.agentscope.harness.agent.sandbox.impl.docker.DockerFilesystemSpec;
import io.agentscope.harness.agent.subagent.SubagentDeclaration;
import io.agentscope.harness.agent.workspace.LocalFsMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/**
 * 学习台装配中心
 *
 * <p>第 1 步先装配「核心组件」对照组：
 * <br>1）labModel —— OpenAI 兼容协议模型（知识点：Model）；
 * <br>2）labStateStore —— JSON 文件会话状态存储（知识点：上下文与 AgentState）；
 * <br>3）labBareAgent —— 裸 ReActAgent 内核，只有提示词 + 工具 + 中间件；
 * <br>4）labCoreAgent —— HarnessAgent 包装同一套内核，但关闭 Harness 高级能力，
 * 用于和裸内核对照，观察 Harness 到底额外做了什么；
 * <br>5）labPermissionAgent —— 打开文件 / shell 工具并配置 allow / ask / deny 规则，
 * 演示权限系统与 HITL 人工确认（知识点：Permission System）；
 * <br>6）labHarnessAgent —— 全能力主 Agent：工作区 + 上下文压缩 + 长期记忆，
 * 后续步骤继续打开子 Agent / 技能 / 计划模式 / Channel。</p>
 *
 * <p>后续步骤会在这里继续装配全能力主 Agent、沙箱 Agent 与 Channel 网关。</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(HarnessLabProperties.class)
public class HarnessLabConfiguration {

    private static final Logger log = LoggerFactory.getLogger(HarnessLabConfiguration.class);

    /**
     * 压缩触发阈值：上下文消息数达到该值就压缩（默认 50，演示调小）
     */
    public static final int COMPACTION_TRIGGER_MESSAGES = 8;

    /**
     * 压缩后保留的最近消息条数（默认 20，演示调小）
     */
    public static final int COMPACTION_KEEP_MESSAGES = 4;

    /**
     * 知识点 Model：OpenAIChatModel 装配。
     * apiKey 解析顺序：配置项 harness.lab.api-key（运行时启动参数注入）
     * → 环境变量 AGENTSCOPE_API_KEY；两者都没有则拒绝启动。
     */
    @Bean
    public Model labModel(HarnessLabProperties properties) {
        String apiKey = properties.getApiKey();
        if (apiKey == null || apiKey.trim().isEmpty()) {
            apiKey = System.getenv("AGENTSCOPE_API_KEY");
        }
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException(
                    "未配置模型密钥：请用启动参数 --harness.lab.api-key=... 或环境变量 AGENTSCOPE_API_KEY 运行时注入，不要写入配置文件");
        }
        return OpenAIChatModel.builder()
                .apiKey(apiKey)
                .baseUrl(properties.getBaseUrl())
                .modelName(properties.getModelName())
                .stream(properties.isStream())
                // formatter 负责把 AgentScope 的 Msg 列表翻译成 OpenAI 请求体
                .formatter(new OpenAIChatFormatter())
                .generateOptions(GenerateOptions.builder()
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        // 学习演示串行调用工具，便于观察每一步
                        .parallelToolCalls(false)
                        .build())
                .build();
    }

    /**
     * 知识点 上下文与 AgentState：会话状态持久化到 JSON 文件，
     * 重启应用后同一 (agentId, userId, sessionId) 的上下文仍可恢复。
     */
    @Bean
    public AgentStateStore labStateStore(HarnessLabProperties properties) {
        return new JsonFileAgentStateStore(Path.of(properties.getStateDirectory()));
    }

    /**
     * 知识点 智能体（对照组）：裸 ReActAgent 内核。
     * ReActAgent 只有「推理 → 行动」循环本体：提示词、模型、工具、中间件、状态存储。
     */
    @Bean
    public ReActAgent labBareAgent(
            Model labModel,
            AgentStateStore labStateStore,
            LabTravelTools labTravelTools,
            LabAuditMiddleware labAuditMiddleware) {
        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(labTravelTools);
        return ReActAgent.builder()
                .name("lab-bare-react")
                .description("裸 ReActAgent 内核对照组")
                .sysPrompt(LabPrompts.BARE_REACT_AGENT)
                .model(labModel)
                .toolkit(toolkit)
                .middleware(labAuditMiddleware)
                .stateStore(labStateStore)
                .maxIters(6)
                .build();
    }

    /**
     * 知识点 智能体 + Harness 架构：HarnessAgent 包装内核。
     * 本 Agent 刻意关闭 Harness 高级能力（压缩 / 记忆 / 文件 / 沙箱 / 子 Agent / 技能），
     * 只保留工作区上下文注入，作为「干净底座」演示核心组件；
     * 全能力版本在后续步骤装配为 labHarnessAgent。
     */
    @Bean
    public HarnessAgent labCoreAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabTravelTools labTravelTools,
            LabAuditMiddleware labAuditMiddleware,
            LabTimeHintMiddleware labTimeHintMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getCoreWorkspaceDirectory()),
                "lab-core 核心组件演示工作区",
                "本工作区属于核心组件演示 Agent，只用于观察工作区上下文注入，不存放业务文件。");

        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(labTravelTools);

        // 本地文件系统：SANDBOXED 模式把可访问路径限制在工作区白名单内，按用户隔离
        LocalFilesystemSpec filesystem = new LocalFilesystemSpec()
                .project(workspace)
                .mode(LocalFsMode.SANDBOXED)
                .isolationScope(IsolationScope.USER);

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-core")
                .description("核心组件演示 Agent（关闭 Harness 高级能力）")
                .sysPrompt(LabPrompts.CORE_AGENT)
                .model(labModel)
                .toolkit(toolkit)
                // order=20 的审计在外层，order=10 的时间提示在内层
                .middleware(labAuditMiddleware)
                .middleware(labTimeHintMiddleware)
                .stateStore(labStateStore)
                .maxIters(6)
                .workspace(workspace)
                .filesystem(filesystem)
                .disableCompaction()
                .disableToolResultEviction()
                .disableMemoryHooks()
                .disableMemoryTools()
                .disableFilesystemTools()
                .disableShellTool()
                .disableWebTools()
                .disableSubagents()
                .disableDynamicSkills()
                .disableDefaultWorkspaceSkills()
                .skillsEnabled(false)
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        // 工作区会自动创建消息总线并注册异步等待工具，本 Agent 没有子任务，移除无关工具
        agent.getToolkit().removeTool("wait_async_results");
        return agent;
    }

    /**
     * 知识点 Permission System + Tool：权限系统演示 Agent。
     *
     * <p>与 lab-core 相反，这里刻意打开文件工具与 shell 工具，并配置三类权限规则：
     * <br>ALLOW：read_file / list_files / glob_files / grep_files 直接放行；
     * <br>ASK：write_file 触发人工确认（HITL），Agent 暂停并发出 RequireUserConfirmEvent；
     * <br>DENY：edit_file 直接拒绝。
     * <br>execute 刻意不配显式规则，走「模式默认决策」，用来观察模式差异：
     * DEFAULT→ASK 暂停、EXPLORE→DENY、BYPASS→ALLOW、DONT_ASK→DENY。
     *
     * <p>权限引擎判定顺序：deny 规则 → ask 规则 → 工具自检（含 EXPLORE 只读检查）
     * → allow 规则 → BYPASS 兜底 → 默认 ASK（DONT_ASK 模式下转为 DENY）。
     * 注意：显式 ask/deny 规则优先于权限模式，BYPASS 也不能越过它们
     * （所以 write_file 在任何模式下都会暂停确认）。</p>
     */
    @Bean
    public HarnessAgent labPermissionAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabAuditMiddleware labAuditMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getPermissionWorkspaceDirectory()),
                "lab-permission 权限系统演示工作区",
                "本工作区属于权限演示 Agent，文件工具与 shell 工具在这里读写，用于观察 allow / ask / deny 规则。");
        // 预置一份示例笔记，方便直接演示 read_file
        Path notes = workspace.resolve("travel-notes.md");
        if (!Files.exists(notes)) {
            try {
                Files.write(notes, ("# 旅游笔记\n\n成都：火锅、大熊猫基地、宽窄巷子。\n"
                        + "杭州：西湖、灵隐寺、龙井村。\n").getBytes(StandardCharsets.UTF_8));
            } catch (IOException exception) {
                throw new IllegalStateException("初始化示例笔记失败：" + notes, exception);
            }
        }

        LocalFilesystemSpec filesystem = new LocalFilesystemSpec()
                .project(workspace)
                .mode(LocalFsMode.SANDBOXED)
                .isolationScope(IsolationScope.USER);

        // ruleContent 传 null 表示「工具级规则」：匹配该工具的每一次调用。
        // 文件 / shell 工具默认不支持更细的内容匹配（matchRule 只认 null），
        // 所以这里全部使用工具级规则，语义最清晰。
        PermissionContextState permissionContext = PermissionContextState.builder()
                .mode(PermissionMode.DEFAULT)
                .addAllowRule("read_file", new PermissionRule("read_file", null, PermissionBehavior.ALLOW, "lab-config"))
                .addAllowRule("list_files", new PermissionRule("list_files", null, PermissionBehavior.ALLOW, "lab-config"))
                .addAllowRule("glob_files", new PermissionRule("glob_files", null, PermissionBehavior.ALLOW, "lab-config"))
                .addAllowRule("grep_files", new PermissionRule("grep_files", null, PermissionBehavior.ALLOW, "lab-config"))
                .addAskRule("write_file", new PermissionRule("write_file", null, PermissionBehavior.ASK, "lab-config"))
                .addDenyRule("edit_file", new PermissionRule("edit_file", null, PermissionBehavior.DENY, "lab-config"))
                .build();

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-permission")
                .description("权限系统演示 Agent（文件 / shell 工具 + allow / ask / deny 规则）")
                .sysPrompt(LabPrompts.PERMISSION_AGENT)
                .model(labModel)
                .middleware(labAuditMiddleware)
                .stateStore(labStateStore)
                .maxIters(6)
                .workspace(workspace)
                .filesystem(filesystem)
                .permissionContext(permissionContext)
                .disableCompaction()
                .disableToolResultEviction()
                .disableMemoryHooks()
                .disableMemoryTools()
                .disableWebTools()
                .disableSubagents()
                .disableDynamicSkills()
                .disableDefaultWorkspaceSkills()
                .skillsEnabled(false)
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        agent.getToolkit().removeTool("wait_async_results");
        return agent;
    }

    /**
     * 知识点 Harness 架构 + 上下文压缩 + 工作区 + 记忆：全能力主 Agent（第 3 步形态）。
     *
     * <p>与 lab-core 的「干净底座」相反，这里打开 Harness 的核心增值能力：
     * <br>1）上下文压缩：消息数达到 COMPACTION_TRIGGER_MESSAGES 就触发，
     * 用模型把旧历史总结成摘要，只保留最近 COMPACTION_KEEP_MESSAGES 条原文；
     * <br>2）长期记忆：每轮结束自动抽取用户稳定事实写入 memory/每日日志，
     * 并整理进 MEMORY.md；同时提供 memory_save / memory_search / memory_get 工具；
     * <br>3）工作区：AGENTS.md 注入系统提示，文件工具按用户隔离读写。
     * 子 Agent / 技能 / 计划模式 / 沙箱 / Channel 在后续步骤打开。</p>
     */
    @Bean
    public HarnessAgent labHarnessAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabTravelTools labTravelTools,
            LabAuditMiddleware labAuditMiddleware,
            LabTimeHintMiddleware labTimeHintMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getHarnessWorkspaceDirectory()),
                "lab-harness 全能力演示工作区",
                "本工作区属于全能力主 Agent：AGENTS.md 是说明书，memory/ 存长期记忆，"
                        + "sessions/ 存会话镜像，业务文件按用户隔离存放。");

        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(labTravelTools);

        LocalFilesystemSpec filesystem = new LocalFilesystemSpec()
                .project(workspace)
                .mode(LocalFsMode.SANDBOXED)
                .isolationScope(IsolationScope.USER);

        // 压缩阈值刻意调小（默认 50 条触发 / 保留 20 条），几轮对话就能观察到压缩发生。
        // keepTokens(0) 表示按消息条数保留，不走动态 token 预算。
        CompactionConfig compaction = CompactionConfig.builder()
                .triggerMessages(COMPACTION_TRIGGER_MESSAGES)
                .keepMessages(COMPACTION_KEEP_MESSAGES)
                .keepTokens(0)
                .summaryPrompt(LabPrompts.COMPACTION_SUMMARY)
                .model(labModel)
                .build();

        // flushTrigger(always)：每轮对话结束都尝试抽取记忆（默认有节流间隔）。
        // consolidationMinGap 默认 30 分钟，演示调成 1 秒，让每轮都能看到 MEMORY.md 整理结果。
        // 整理提示词必须恰好含两个 %d，框架填入 token / 字符上限。
        MemoryConfig memory = MemoryConfig.builder()
                .flushPrompt(LabPrompts.MEMORY_FLUSH)
                .consolidationPrompt(LabPrompts.MEMORY_CONSOLIDATION)
                .flushTrigger(MemoryConfig.FlushTrigger.always())
                .consolidationMinGap(Duration.ofSeconds(1))
                .build();

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-harness")
                .description("全能力主 Agent（工作区 + 压缩 + 记忆，后续步骤继续扩展）")
                .sysPrompt(LabPrompts.HARNESS_AGENT)
                .model(labModel)
                .toolkit(toolkit)
                .middleware(labAuditMiddleware)
                .middleware(labTimeHintMiddleware)
                .stateStore(labStateStore)
                .maxIters(8)
                .workspace(workspace)
                .filesystem(filesystem)
                .compaction(compaction)
                .memory(memory)
                .disableShellTool()
                .disableWebTools()
                .disableSubagents()
                .disableDynamicSkills()
                .disableDefaultWorkspaceSkills()
                .skillsEnabled(false)
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        agent.getToolkit().removeTool("wait_async_results");
        return agent;
    }

    /**
     * 知识点 Filesystem（远程共享形态）：RemoteFilesystemSpec + InMemoryStore。
     *
     * <p>与 lab-harness 的本地按用户隔离相反，这里所有用户共享同一份文件
     * （IsolationScope.GLOBAL）：alice 写的文件 bob 也能读到。
     * InMemoryStore 是演示用内存存储，重启即清空；生产可换成 Redis / 数据库实现的 BaseStore。
     * 三种文件系统形态（Local / Remote / Sandbox）对上层工具完全透明，
     * 同一套 read_file / write_file 工具在不同形态下行为一致。</p>
     */
    @Bean
    public HarnessAgent labSharedAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabAuditMiddleware labAuditMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getSharedWorkspaceDirectory()),
                "lab-shared 共享文件演示工作区",
                "本工作区的业务文件存放在共享远程存储（演示用内存存储），所有用户可见同一份文件。");

        RemoteFilesystemSpec filesystem = new RemoteFilesystemSpec(new InMemoryStore())
                .isolationScope(IsolationScope.GLOBAL);

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-shared")
                .description("共享文件系统演示 Agent（远程存储 + 全局隔离）")
                .sysPrompt(LabPrompts.SHARED_AGENT)
                .model(labModel)
                .middleware(labAuditMiddleware)
                // 远程文件系统要求分布式状态存储；单机演示用委托包装类满足契约（见类注释）
                .stateStore(new LabSharedStateStore(labStateStore))
                .maxIters(6)
                .workspace(workspace)
                .filesystem(filesystem)
                .disableCompaction()
                .disableToolResultEviction()
                .disableMemoryHooks()
                .disableMemoryTools()
                .disableShellTool()
                .disableWebTools()
                .disableSubagents()
                .disableDynamicSkills()
                .disableDefaultWorkspaceSkills()
                .skillsEnabled(false)
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        agent.getToolkit().removeTool("wait_async_results");
        return agent;
    }

    /**
     * 知识点 Sandbox（Docker 沙箱）：条件装配，harness.lab.sandbox-enabled=true 才创建。
     *
     * <p>DockerFilesystemSpec 把文件与 shell 操作全部放进 Docker 容器：
     * DockerSandbox 底层用 docker CLI（ProcessBuilder 继承环境变量），
     * 所以启动前导出 DOCKER_HOST=ssh://root@172.16.75.106 即可用远程服务器上的 Docker，
     * 服务器需已拉取 sandbox-image 镜像（默认 ubuntu:22.04）。
     * 工作区投影是单向的（宿主机 → 容器）：默认只把 AGENTS.md / skills / subagents /
     * knowledge / .skills-cache 这些「说明资产」打包注入容器；
     * 容器里写的业务文件默认留在容器内，不回传宿主机。</p>
     */
    @Bean
    @ConditionalOnProperty(prefix = "harness.lab", name = "sandbox-enabled", havingValue = "true")
    public HarnessAgent labSandboxAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabAuditMiddleware labAuditMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getSandboxWorkspaceDirectory()),
                "lab-sandbox 沙箱演示工作区（宿主机侧）",
                "本目录的 AGENTS.md 等说明资产会被单向投影进沙箱容器；容器内写的业务文件默认留在容器里。");

        DockerFilesystemSpec filesystem = new DockerFilesystemSpec()
                .image(properties.getSandboxImage());
        // isolationScope 定义在父类 SandboxFilesystemSpec 上，返回父类型，所以单独一行调用
        filesystem.isolationScope(IsolationScope.USER);

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-sandbox")
                .description("Docker 沙箱演示 Agent（文件 / shell 全部在容器内执行）")
                .sysPrompt(LabPrompts.SANDBOX_AGENT)
                .model(labModel)
                .middleware(labAuditMiddleware)
                .stateStore(labStateStore)
                .maxIters(6)
                .workspace(workspace)
                .filesystem(filesystem)
                .disableCompaction()
                .disableToolResultEviction()
                .disableMemoryHooks()
                .disableMemoryTools()
                .disableWebTools()
                .disableSubagents()
                .disableDynamicSkills()
                .disableDefaultWorkspaceSkills()
                .skillsEnabled(false)
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        agent.getToolkit().removeTool("wait_async_results");
        return agent;
    }

    /**
     * 知识点 14 子 Agent：天气研究员声明。
     *
     * <p>SubagentDeclaration 描述一个子 Agent 的身份与能力：
     * inlineAgentsBody 直接作为子 Agent 的系统提示词（无需单独建工作区目录）；
     * mode=SUBAGENT 表示它只能被派发、不能当主入口；
     * tools 是「继承父工具的白名单」—— 子 Agent 从父 Agent 继承工具，但只保留白名单内的，
     * 所以这里只留 query_weather，体现子 Agent 能力受限。
     * 不设置 model，子 Agent 缺省继承父 Agent 的模型。</p>
     */
    @Bean
    public SubagentDeclaration labWeatherSubagent() {
        return SubagentDeclaration.builder()
                .name("weather-researcher")
                .description("天气研究员：查询指定城市天气，只继承 query_weather 工具")
                .inlineAgentsBody(LabPrompts.SUBAGENT_WEATHER)
                .mode(SubagentDeclaration.Mode.SUBAGENT)
                .tools(java.util.List.of("query_weather"))
                .build();
    }

    /**
     * 知识点 14 子 Agent：预算分析师声明。只继承 calculate_budget 工具。
     */
    @Bean
    public SubagentDeclaration labBudgetSubagent() {
        return SubagentDeclaration.builder()
                .name("budget-analyst")
                .description("预算分析师：计算旅行预算，只继承 calculate_budget 工具")
                .inlineAgentsBody(LabPrompts.SUBAGENT_BUDGET)
                .mode(SubagentDeclaration.Mode.SUBAGENT)
                .tools(java.util.List.of("calculate_budget"))
                .build();
    }

    /**
     * 知识点 14 子 Agent + 15 技能：编排演示 Agent。
     *
     * <p>子 Agent：通过 .subagent(...) 注册两个声明，父 Agent 自动获得
     * agent_spawn / agent_send / task_output / task_list / task_cancel / wait_async_results 工具，
     * 可同步或后台派发子任务。父 Agent 必须注册 LabTravelTools，
     * 子 Agent 才能按白名单继承到 query_weather / calculate_budget。</p>
     *
     * <p>技能：skillsEnabled(true) 且保留默认工作区技能发现，
     * 工作区 skills/travel-planning/SKILL.md 会被自动发现，
     * 模型可用 load_skill_through_path 按需加载技能正文（关闭动态技能生成，只用静态技能）。</p>
     */
    @Bean
    public HarnessAgent labOrchestratorAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabTravelTools labTravelTools,
            SubagentDeclaration labWeatherSubagent,
            SubagentDeclaration labBudgetSubagent,
            LabAuditMiddleware labAuditMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getOrchestratorWorkspaceDirectory()),
                "lab-orchestrator 子 Agent / 技能演示工作区",
                "本工作区属于编排演示 Agent：skills/ 下预置 travel-planning 技能，"
                        + "agents/ 下是子 Agent 的隔离运行时目录。");
        seedSkill(workspace, "travel-planning", LabPrompts.TRAVEL_PLANNING_SKILL);

        // 父 Agent 注册业务工具，子 Agent 才能按白名单继承
        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(labTravelTools);

        LocalFilesystemSpec filesystem = new LocalFilesystemSpec()
                .project(workspace)
                .mode(LocalFsMode.SANDBOXED)
                .isolationScope(IsolationScope.USER);

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-orchestrator")
                .description("子 Agent 编排 + 技能演示 Agent")
                .sysPrompt(LabPrompts.ORCHESTRATOR_AGENT)
                .model(labModel)
                .toolkit(toolkit)
                .middleware(labAuditMiddleware)
                .stateStore(labStateStore)
                // 编排 + 子 Agent 往返需要更多迭代轮次
                .maxIters(12)
                .workspace(workspace)
                .filesystem(filesystem)
                .subagent(labWeatherSubagent)
                .subagent(labBudgetSubagent)
                .skillsEnabled(true)
                .disableDynamicSkills()
                .disableCompaction()
                .disableToolResultEviction()
                .disableMemoryHooks()
                .disableMemoryTools()
                .disableShellTool()
                .disableWebTools()
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        // 保留 wait_async_results：后台子任务需要它等待结果
        return agent;
    }

    /**
     * 知识点 16 计划模式：规划演示 Agent。
     *
     * <p>enablePlanMode() 打开计划模式，父 Agent 获得 plan_enter / plan_write / plan_exit / todo_write 工具：
     * <br>PLAN 阶段只允许读类工具与计划控制工具，写业务文件 / 执行命令会被合成 DENIED 拦截；
     * <br>plan_exit 的 checkPermissions 恒返回 ASK，触发与权限系统相同的人工确认（HITL）：
     * Agent 暂停并发出 RequireUserConfirmEvent，用户用 ConfirmResult 批准后才进入 BUILD 阶段写文件。</p>
     *
     * <p>打开文件工具（BUILD 阶段要把行程落成文件），关闭子 Agent / 技能 / 记忆 / 压缩以聚焦计划模式。</p>
     */
    @Bean
    public HarnessAgent labPlannerAgent(
            Model labModel,
            AgentStateStore labStateStore,
            HarnessLabProperties properties,
            LabAuditMiddleware labAuditMiddleware) {
        Path workspace = prepareWorkspace(
                Path.of(properties.getPlannerWorkspaceDirectory()),
                "lab-planner 计划模式演示工作区",
                "本工作区属于计划模式演示 Agent：计划文件与执行阶段写出的行程文件都存放在这里（按用户隔离）。");

        LocalFilesystemSpec filesystem = new LocalFilesystemSpec()
                .project(workspace)
                .mode(LocalFsMode.SANDBOXED)
                .isolationScope(IsolationScope.USER);

        HarnessAgent agent = HarnessAgent.builder()
                .name("lab-planner")
                .description("计划模式演示 Agent（PLAN 只读规划 → plan_exit 人工确认 → BUILD 执行）")
                .sysPrompt(LabPrompts.PLANNER_AGENT)
                .model(labModel)
                .middleware(labAuditMiddleware)
                .stateStore(labStateStore)
                .maxIters(12)
                .workspace(workspace)
                .filesystem(filesystem)
                .enablePlanMode()
                .disableCompaction()
                .disableToolResultEviction()
                .disableMemoryHooks()
                .disableMemoryTools()
                .disableShellTool()
                .disableWebTools()
                .disableSubagents()
                .disableDynamicSkills()
                .disableDefaultWorkspaceSkills()
                .skillsEnabled(false)
                .disableToolsConfig()
                .disableAtPathExpansion()
                .enableAgentTracingLog(false)
                .build();
        agent.getToolkit().removeTool("wait_async_results");
        return agent;
    }

    /**
     * 知识点 智能体（结构化输出）：专用意图分类内核。
     * 不注册业务工具，call(msgs, LabRouteDecision.class, ctx) 时框架临时注册
     * generate_response 工具，把模型输出收敛为 LabRouteDecision 的 JSON Schema。
     */
    @Bean
    public ReActAgent labIntentAgent(Model labModel, AgentStateStore labStateStore) {
        return ReActAgent.builder()
                .name("lab-intent")
                .description("结构化输出演示：旅游意图分类器")
                .sysPrompt(LabPrompts.STRUCTURED_INTENT)
                .model(labModel)
                .stateStore(labStateStore)
                .maxIters(3)
                .build();
    }

    /**
     * 知识点 17 Channel / Gateway：多 Agent 路由网关。
     *
     * <p>GatewayBootstrap 把已构建好的 Agent 注册进网关并指定主 Agent：
     * 这里直接复用第 3 步的 labHarnessAgent（不重新建模型 / 内核），
     * 以 id="main" 注册并 mainAgent("main") 设为路由兜底。
     * build() 只要求至少注册一个 Agent，预构建 Agent 无需在网关里再配模型。
     * 网关负责把「通道入站消息」按 (userId, sessionId) 路由到对应 Agent 的一轮对话，
     * 并统一管理会话身份、出站投递与子 Agent 暴露。</p>
     */
    @Bean
    public GatewayBootstrap labGateway(HarnessAgent labHarnessAgent) {
        return GatewayBootstrap.builder()
                .agent("main", labHarnessAgent)
                .mainAgent("main")
                .build();
    }

    /**
     * 知识点 17 Channel：ChatUi 通道（默认 DmScope.MAIN）。
     *
     * <p>ChatUiChannel 是「无外部传输」的直连通道：调用方用程序化 API 提交消息、
     * 反应式拿回 Agent 回复，适合内嵌 Web Chat / CLI。它由 labGateway.chatUiChannel()
     * 预接线到网关，无需 start()（start/stop 只用于 Slack / Telegram 等外部通道）。
     * send(SendOptions.of(userId, sessionId), text) 用显式身份路由：
     * userId 决定命名空间隔离，sessionId 决定会话；sendStream 返回细粒度 AgentEvent 流；
     * pollOutbound 取出网关缓冲的主动出站消息。</p>
     */
    @Bean
    public ChatUiChannel labChatUiChannel(GatewayBootstrap labGateway) {
        return labGateway.chatUiChannel();
    }

    /**
     * 初始化工作区目录与 AGENTS.md。
     * AGENTS.md 是工作区的「说明书」，WorkspaceContextMiddleware 会把它注入系统提示，
     * 这是 Harness「工作区即事实来源」理念的最小体现。
     */
    static Path prepareWorkspace(Path workspace, String title, String description) {
        try {
            Files.createDirectories(workspace);
            Path agentsMd = workspace.resolve("AGENTS.md");
            if (!Files.exists(agentsMd)) {
                String content = "# " + title + "\n\n" + description + "\n";
                Files.write(agentsMd, content.getBytes(StandardCharsets.UTF_8));
            }
            return workspace;
        } catch (IOException exception) {
            throw new IllegalStateException("初始化工作区失败：" + workspace, exception);
        }
    }

    /**
     * 在工作区 skills/&lt;name&gt;/SKILL.md 预置一个静态技能。
     * 技能由 WorkspaceSkillRepository 通过 glob SKILL.md 发现，
     * frontmatter 的 name 即技能标识，模型用 load_skill_through_path 按需加载正文。
     */
    static void seedSkill(Path workspace, String skillName, String skillMarkdown) {
        try {
            Path skillDir = workspace.resolve("skills").resolve(skillName);
            Files.createDirectories(skillDir);
            Path skillFile = skillDir.resolve("SKILL.md");
            if (!Files.exists(skillFile)) {
                Files.write(skillFile, skillMarkdown.getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException exception) {
            throw new IllegalStateException("初始化技能失败：" + skillName, exception);
        }
    }
}