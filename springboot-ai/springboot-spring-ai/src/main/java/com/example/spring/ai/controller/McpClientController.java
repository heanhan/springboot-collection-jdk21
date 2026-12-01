package com.example.spring.ai.controller;

import com.example.spring.ai.mcp.McpClientLearningService;
import com.example.spring.ai.model.dto.McpToolCallRequest;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * MCP 客户端学习接口。
 * 这些接口通过标准 MCP SDK 连接 /mcp，而不是直接调用本应用的 Java 方法。
 */
@RestController
@RequestMapping("/api/ai/mcp")
public class McpClientController
{
    @Resource
    private McpClientLearningService mcpClientLearningService;

    @GetMapping("/info")
    public McpSchema.InitializeResult serverInfo()
    {
        return mcpClientLearningService.serverInfo();
    }

    @GetMapping("/tools")
    public McpSchema.ListToolsResult listTools()
    {
        return mcpClientLearningService.listTools();
    }

    @PostMapping("/tools/call")
    public McpSchema.CallToolResult callTool(@Valid @RequestBody McpToolCallRequest request)
    {
        return mcpClientLearningService.callTool(request);
    }
}
