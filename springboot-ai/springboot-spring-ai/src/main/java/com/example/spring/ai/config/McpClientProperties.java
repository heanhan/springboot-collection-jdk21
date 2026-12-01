package com.example.spring.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * MCP 客户端学习接口配置。
 * 默认连接本应用的 /mcp，也可以改成其他 MCP Server 地址。
 */
@ConfigurationProperties(prefix = "app.mcp.client")
public class McpClientProperties
{
    private String endpoint = "http://127.0.0.1:8088/mcp";

    private Duration requestTimeout = Duration.ofSeconds(30);

    private Duration initializationTimeout = Duration.ofSeconds(10);

    public String getEndpoint()
    {
        return endpoint;
    }

    public void setEndpoint(String endpoint)
    {
        this.endpoint = endpoint;
    }

    public Duration getRequestTimeout()
    {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout)
    {
        this.requestTimeout = requestTimeout;
    }

    public Duration getInitializationTimeout()
    {
        return initializationTimeout;
    }

    public void setInitializationTimeout(Duration initializationTimeout)
    {
        this.initializationTimeout = initializationTimeout;
    }
}
