package com.example.ai.alibaba.hello.model.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 通用对话入参
 */
public class ChatRequest {

    /**
     * 用户问题
     */
    @NotBlank(message = "message 不能为空")
    private String message;

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
