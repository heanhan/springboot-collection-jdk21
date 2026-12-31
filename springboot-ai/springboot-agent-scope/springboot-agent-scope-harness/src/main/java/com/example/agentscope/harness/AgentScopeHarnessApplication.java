package com.example.agentscope.harness;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * AgentScope Harness 全能力学习台启动类
 *
 * <p>本模块与 springboot-agent-scope-travel 并列：travel 演示「多智能体 + RAG 业务编排」，
 * 本模块把 AgentScope Java 2.0.4 的核心组件与 Harness 各项能力逐一做成可调用、可观察的接口，
 * 覆盖：智能体、消息与事件、Middleware、Model、权限系统、工具、上下文与 AgentState、
 * Harness 架构、上下文压缩、工作区、记忆、文件系统、沙箱、子 Agent、技能、计划模式、Channel。</p>
 */
@SpringBootApplication
public class AgentScopeHarnessApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentScopeHarnessApplication.class, args);
    }
}