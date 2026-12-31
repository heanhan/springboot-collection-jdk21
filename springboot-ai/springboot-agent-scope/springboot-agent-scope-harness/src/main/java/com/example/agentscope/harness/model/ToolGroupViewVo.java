package com.example.agentscope.harness.model;

import java.util.List;

/**
 * 工具分组演示视图
 *
 * <p>allTools 是注册的全部工具；visibleTools 是按当前激活分组过滤后
 * 模型真正能看到的工具 —— 分组就是「动态工具面」的开关。</p>
 */
public class ToolGroupViewVo {

    private List<String> activeGroups;

    private List<String> allTools;

    private List<String> visibleTools;

    public ToolGroupViewVo() {
    }

    public ToolGroupViewVo(List<String> activeGroups, List<String> allTools, List<String> visibleTools) {
        this.activeGroups = activeGroups;
        this.allTools = allTools;
        this.visibleTools = visibleTools;
    }

    public List<String> getActiveGroups() {
        return activeGroups;
    }

    public void setActiveGroups(List<String> activeGroups) {
        this.activeGroups = activeGroups;
    }

    public List<String> getAllTools() {
        return allTools;
    }

    public void setAllTools(List<String> allTools) {
        this.allTools = allTools;
    }

    public List<String> getVisibleTools() {
        return visibleTools;
    }

    public void setVisibleTools(List<String> visibleTools) {
        this.visibleTools = visibleTools;
    }
}