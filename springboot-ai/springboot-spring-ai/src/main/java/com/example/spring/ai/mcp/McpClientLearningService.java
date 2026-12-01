package com.example.spring.ai.mcp;

import com.example.spring.ai.config.McpClientProperties;
import com.example.spring.ai.exception.AIServiceException;
import com.example.spring.ai.model.dto.McpToolCallRequest;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * MCP 客户端学习服务。
 * 每次调用创建独立会话，完整执行 initialize、notifications/initialized、工具列表或工具调用，最后关闭会话。
 * 这样可以直接观察协议握手，也避免示例应用启动时连接自身 Server 造成初始化顺序问题。
 */
@Service
public class McpClientLearningService
{
    private static final Logger log = LoggerFactory.getLogger(McpClientLearningService.class);

    private static final String CLIENT_NAME = "spring-ai-learning-client";

    private static final String CLIENT_VERSION = "1.0.0";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    @Resource
    private McpClientProperties properties;

    public McpSchema.InitializeResult serverInfo()
    {
        try (McpSyncClient client = createClient())
        {
            return client.initialize();
        }
        catch (RuntimeException exception)
        {
            throw clientException(exception);
        }
    }

    public McpSchema.ListToolsResult listTools()
    {
        try (McpSyncClient client = createClient())
        {
            client.initialize();
            return client.listTools();
        }
        catch (RuntimeException exception)
        {
            throw clientException(exception);
        }
    }

    public McpSchema.CallToolResult callTool(McpToolCallRequest request)
    {
        try (McpSyncClient client = createClient())
        {
            client.initialize();
            McpSchema.CallToolRequest callRequest = McpSchema.CallToolRequest
                    .builder(request.getName())
                    .arguments(request.getArguments())
                    .build();
            return client.callTool(callRequest);
        }
        catch (RuntimeException exception)
        {
            throw clientException(exception);
        }
    }

    private McpSyncClient createClient()
    {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport
                .builder(properties.getEndpoint())
                .connectTimeout(CONNECT_TIMEOUT)
                .build();

        return McpClient.sync(transport)
                .clientInfo(McpSchema.Implementation.builder(CLIENT_NAME, CLIENT_VERSION).build())
                .requestTimeout(properties.getRequestTimeout())
                .initializationTimeout(properties.getInitializationTimeout())
                .build();
    }

    private AIServiceException clientException(RuntimeException exception)
    {
        log.error("MCP 客户端调用失败，异常类型={}", exception.getClass().getName());
        return new AIServiceException(HttpStatus.BAD_GATEWAY,
                "MCP Server 连接或协议调用失败，请检查服务地址、协议版本和服务端日志");
    }
}
