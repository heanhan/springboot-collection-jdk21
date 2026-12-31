package com.example.agentscope.harness.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 权限模式切换请求
 *
 * <p>mode 取值：DEFAULT / ACCEPT_EDITS / EXPLORE / BYPASS / DONT_ASK。
 * EXPLORE 只读（写类工具直接拒绝）；DONT_ASK 把需要确认的操作直接拒绝；
 * BYPASS 放行未被显式规则约束的操作（显式 ask/deny 规则仍然优先）。</p>
 */
public class PermissionModeRequest {

    @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "userId 只允许字母数字下划线中划线")
    private String userId = "local-demo-user";

    @NotBlank(message = "sessionId 不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "sessionId 只允许字母数字下划线中划线")
    private String sessionId;

    @NotBlank(message = "mode 不能为空")
    private String mode;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }
}