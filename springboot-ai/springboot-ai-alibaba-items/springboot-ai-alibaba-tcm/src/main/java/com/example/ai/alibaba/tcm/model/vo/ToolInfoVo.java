package com.example.ai.alibaba.tcm.model.vo;

/**
 * 工具信息出参
 */
public class ToolInfoVo {

    private String name;
    private String description;

    public ToolInfoVo() {
    }

    public ToolInfoVo(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
