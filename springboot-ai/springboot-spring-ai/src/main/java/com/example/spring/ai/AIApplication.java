package com.example.spring.ai;

import com.example.spring.ai.config.McpClientProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Spring AI 2.1 学习应用入口。
 */
@SpringBootApplication
@EnableConfigurationProperties(McpClientProperties.class)
public class AIApplication
{
    public static void main(String[] args)
    {
        SpringApplication.run(AIApplication.class, args);
    }
}
