package com.example.agentscope.harness.model;

import java.util.Map;

/**
 * 工具 Schema 视图：模型眼中「这个工具长什么样」
 *
 * <p>parameters 是 JSON Schema，模型据此生成工具调用参数。</p>
 */
public class ToolSchemaVo {

    private String name;

    private String description;

    private Map<String, Object> parameters;

    public ToolSchemaVo() {
    }

    public ToolSchemaVo(String name, String description, Map<String, Object> parameters) {
        this.name = name;
        this.description = description;
        this.parameters = parameters;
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

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }
}