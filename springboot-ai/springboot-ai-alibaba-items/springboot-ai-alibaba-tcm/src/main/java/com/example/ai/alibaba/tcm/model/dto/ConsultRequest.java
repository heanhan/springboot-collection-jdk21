package com.example.ai.alibaba.tcm.model.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 中医问诊入参
 */
public class ConsultRequest {

    /**
     * 患者主诉或问题
     */
    @NotBlank(message = "message 不能为空")
    private String message;

    /**
     * 会话线程 ID（对应 ReactAgent MemorySaver 的 threadId），为空时由服务端生成
     */
    private String threadId;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getThreadId() {
        return threadId;
    }

    public void setThreadId(String threadId) {
        this.threadId = threadId;
    }
}
