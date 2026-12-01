package com.example.spring.ai.model.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.HashMap;
import java.util.Map;

/**
 * MCP 工具调用请求。
 * arguments 对应 MCP 协议 tools/call 中的参数对象。
 */
public class McpToolCallRequest
{
    @NotBlank(message = "name 不能为空")
    private String name;

    private Map<String, Object> arguments = new HashMap<String, Object>();

    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public Map<String, Object> getArguments()
    {
        return arguments;
    }

    public void setArguments(Map<String, Object> arguments)
    {
        this.arguments = arguments;
    }
}
