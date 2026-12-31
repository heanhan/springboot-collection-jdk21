package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

/**
 * 工具直调请求：不经过模型，手工构造参数执行工具
 *
 * <p>agent 取值 core / permission，决定用哪个 Agent 的 Toolkit。
 * 注意：Toolkit.callTool 是底层执行入口，不经过权限引擎 ——
 * 权限拦截发生在 Agent 的推理循环里，这是两个层次。</p>
 */
public class ToolCallRequest {

    private String agent = "core";

    @NotBlank(message = "toolName 不能为空")
    private String toolName;

    private Map<String, Object> input;

    public String getAgent() {
        return agent;
    }

    public void setAgent(String agent) {
        this.agent = agent;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public Map<String, Object> getInput() {
        return input;
    }

    public void setInput(Map<String, Object> input) {
        this.input = input;
    }
}