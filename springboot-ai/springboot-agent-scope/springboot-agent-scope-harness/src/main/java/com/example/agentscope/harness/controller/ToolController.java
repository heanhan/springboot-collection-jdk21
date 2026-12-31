package com.example.agentscope.harness.controller;

import com.example.agentscope.harness.model.ToolCallRequest;
import com.example.agentscope.harness.model.ToolCallResponse;
import com.example.agentscope.harness.model.ToolGroupActivateRequest;
import com.example.agentscope.harness.model.ToolGroupViewVo;
import com.example.agentscope.harness.model.ToolSchemaVo;
import com.example.agentscope.harness.service.LabToolService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识点 6：Tool（工具系统）
 *
 * <p>/schemas 看模型眼中的工具说明书；/call 绕过模型手工执行工具；
 * /groups 与 /groups/activate 演示工具分组的动态开关 ——
 * 停用的组内工具会从模型可见列表里消失。</p>
 */
@RestController
@RequestMapping("/harness/tools")
public class ToolController {

    @Resource
    private LabToolService labToolService;

    /**
     * 列出 Agent 当前可见的工具 Schema（agent=core / permission）
     */
    @GetMapping("/schemas")
    public List<ToolSchemaVo> schemas(@RequestParam(defaultValue = "core") String agent) {
        return labToolService.schemas(agent);
    }

    /**
     * 手工直调工具，例如 {"toolName":"query_weather","input":{"city":"成都"}}
     */
    @PostMapping("/call")
    public ToolCallResponse call(@Valid @RequestBody ToolCallRequest request) {
        return labToolService.call(request);
    }

    /**
     * 查看分组演示 Toolkit 的激活状态与可见工具
     */
    @GetMapping("/groups")
    public ToolGroupViewVo groups() {
        return labToolService.groups();
    }

    /**
     * 批量激活 / 停用工具组，例如 {"groups":["plan-group"],"active":true}
     */
    @PostMapping("/groups/activate")
    public ToolGroupViewVo activateGroups(@Valid @RequestBody ToolGroupActivateRequest request) {
        return labToolService.activateGroups(request);
    }
}