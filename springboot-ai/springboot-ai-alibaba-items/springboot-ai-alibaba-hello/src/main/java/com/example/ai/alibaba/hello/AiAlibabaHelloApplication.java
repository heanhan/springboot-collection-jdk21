package com.example.ai.alibaba.hello;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring AI Alibaba 2.1.0.1 入门示例启动类。
 *
 * <p>基于阿里云百炼（DashScope）平台，演示 ChatClient 对话、流式输出、参数覆盖、
 * 结构化输出、工具调用、Session 会话记忆以及 ReactAgent 智能体。</p>
 */
@SpringBootApplication
public class AiAlibabaHelloApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiAlibabaHelloApplication.class, args);
    }
}
