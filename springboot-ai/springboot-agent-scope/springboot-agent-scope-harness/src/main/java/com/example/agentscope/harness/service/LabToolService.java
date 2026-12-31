package com.example.agentscope.harness.service;

import com.alibaba.fastjson2.JSON;
import com.example.agentscope.harness.config.HarnessLabProperties;
import com.example.agentscope.harness.model.ToolCallRequest;
import com.example.agentscope.harness.model.ToolCallResponse;
import com.example.agentscope.harness.model.ToolGroupActivateRequest;
import com.example.agentscope.harness.model.ToolGroupViewVo;
import com.example.agentscope.harness.model.ToolSchemaVo;
import com.example.agentscope.harness.tool.LabTravelTools;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.ContentBlock;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.message.ToolResultBlock;
import io.agentscope.core.message.ToolUseBlock;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.tool.ToolCallParam;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/**
 * 知识点 Tool：工具 Schema 观察、手工直调、工具分组动态开关
 *
 * <p>三个层次：
 * <br>1）getToolSchemas() —— 模型看到的工具说明书（名称 / 描述 / 参数 JSON Schema）；
 * <br>2）callTool(ToolCallParam) —— 绕过模型手工执行工具，注意这是底层入口，
 * 不经过权限引擎（权限拦截发生在 Agent 推理循环的 acting 阶段）；
 * <br>3）工具分组 —— 把工具划进组，按组激活 / 停用，控制模型每一轮可见的工具面。
 * 分组演示用独立 Toolkit，避免影响其他演示 Agent。</p>
 */
@Service
public class LabToolService {

    private final HarnessAgent labCoreAgent;
    private final HarnessAgent labPermissionAgent;
    private final Duration timeout;

    /**
     * 分组演示专用 Toolkit：天气组默认激活，预算行程组默认停用
     */
    private final Toolkit groupDemoToolkit;

    public LabToolService(
            HarnessAgent labCoreAgent,
            HarnessAgent labPermissionAgent,
            LabTravelTools labTravelTools,
            HarnessLabProperties properties) {
        this.labCoreAgent = labCoreAgent;
        this.labPermissionAgent = labPermissionAgent;
        this.timeout = Duration.ofSeconds(properties.getTimeoutSeconds());

        this.groupDemoToolkit = new Toolkit();
        this.groupDemoToolkit.registerTool(labTravelTools);
        this.groupDemoToolkit.createToolGroup("weather-group", "天气查询工具组", true);
        this.groupDemoToolkit.createToolGroup("plan-group", "预算与行程工具组", false);
        this.groupDemoToolkit.addToolToGroup("weather-group", "query_weather");
        this.groupDemoToolkit.addToolToGroup("plan-group", "calculate_budget");
        this.groupDemoToolkit.addToolToGroup("plan-group", "itinerary_template");
    }

    /**
     * 列出某个 Agent 当前对模型可见的全部工具 Schema
     */
    public List<ToolSchemaVo> schemas(String agent) {
        Toolkit toolkit = resolveToolkit(agent);
        List<ToolSchemaVo> views = new ArrayList<ToolSchemaVo>();
        for (ToolSchema schema : toolkit.getToolSchemas()) {
            views.add(new ToolSchemaVo(schema.getName(), schema.getDescription(), schema.getParameters()));
        }
        return views;
    }

    /**
     * 手工直调工具：自己构造 ToolUseBlock + 参数，观察工具原始输出
     */
    public ToolCallResponse call(ToolCallRequest request) {
        Toolkit toolkit = resolveToolkit(request.getAgent());
        Map<String, Object> input = request.getInput() == null ? Map.of() : request.getInput();
        // content 是参数的原始 JSON 字符串：执行器用它做 Schema 校验，
        // input 是解析后的 Map，两者都要给，缺一不可。
        ToolUseBlock toolUseBlock = ToolUseBlock.builder()
                .id("manual-" + UUID.randomUUID().toString().replace("-", ""))
                .name(request.getToolName())
                .input(input)
                .content(JSON.toJSONString(input))
                .build();
        RuntimeContext ctx = RuntimeContext.builder()
                .userId("local-demo-user")
                .sessionId("tool-direct")
                .build();
        ToolCallParam param = ToolCallParam.builder()
                .toolUseBlock(toolUseBlock)
                .input(input)
                .runtimeContext(ctx)
                .build();
        long start = System.currentTimeMillis();
        ToolResultBlock result = toolkit.callTool(param).block(timeout);
        if (result == null) {
            throw new IllegalStateException("工具未返回结果：" + request.getToolName());
        }
        StringBuilder output = new StringBuilder();
        for (ContentBlock block : result.getOutput()) {
            if (block instanceof TextBlock text) {
                output.append(text.getText());
            }
        }
        return new ToolCallResponse(
                request.getToolName(),
                String.valueOf(result.getState()),
                output.toString(),
                System.currentTimeMillis() - start);
    }

    /**
     * 查看分组演示 Toolkit 的激活状态与可见工具
     */
    public ToolGroupViewVo groups() {
        List<String> allTools = new ArrayList<String>(new TreeSet<String>(groupDemoToolkit.getToolNames()));
        List<String> visibleTools = new ArrayList<String>();
        for (ToolSchema schema : groupDemoToolkit.getToolSchemas()) {
            visibleTools.add(schema.getName());
        }
        return new ToolGroupViewVo(groupDemoToolkit.getActiveGroups(), allTools, visibleTools);
    }

    /**
     * 批量激活 / 停用工具组，返回切换后的视图
     */
    public ToolGroupViewVo activateGroups(ToolGroupActivateRequest request) {
        groupDemoToolkit.updateToolGroups(request.getGroups(), request.isActive());
        return groups();
    }

    private Toolkit resolveToolkit(String agent) {
        if ("permission".equals(agent)) {
            return labPermissionAgent.getToolkit();
        }
        if ("core".equals(agent) || agent == null || agent.trim().isEmpty()) {
            return labCoreAgent.getToolkit();
        }
        throw new IllegalArgumentException("未知 agent：" + agent + "，可选值 core / permission");
    }
}