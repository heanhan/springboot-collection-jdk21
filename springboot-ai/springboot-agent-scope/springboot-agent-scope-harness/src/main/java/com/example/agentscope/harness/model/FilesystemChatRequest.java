package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 文件系统 / 沙箱演示对话请求
 *
 * <p>在通用对话请求基础上多一个 agent 字段，用来选择文件系统形态：
 * harness = 本地文件系统（SANDBOXED 模式，按用户隔离），
 * shared = 远程共享文件系统（内存存储，全局共享），
 * sandbox = Docker 沙箱（需启动时开启 harness.lab.sandbox-enabled=true）。</p>
 */
public class FilesystemChatRequest extends LabChatRequest {

    /**
     * 目标 Agent：harness / shared / sandbox，缺省 harness
     */
    @NotBlank(message = "agent 不能为空")
    @Pattern(regexp = "^(harness|shared|sandbox)$", message = "agent 只能是 harness、shared 或 sandbox")
    private String agent = "harness";

    public String getAgent() {
        return agent;
    }

    public void setAgent(String agent) {
        this.agent = agent;
    }
}