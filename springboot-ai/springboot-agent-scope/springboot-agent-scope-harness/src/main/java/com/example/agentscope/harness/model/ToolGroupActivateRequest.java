package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 工具分组激活请求：批量开 / 关工具组
 */
public class ToolGroupActivateRequest {

    @NotEmpty(message = "groups 不能为空")
    private List<String> groups;

    /**
     * true 激活（组内工具对模型可见）；false 停用（组内工具从 Schema 列表隐藏）
     */
    private boolean active;

    public List<String> getGroups() {
        return groups;
    }

    public void setGroups(List<String> groups) {
        this.groups = groups;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}