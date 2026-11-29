package com.example.portal.dto;

import jakarta.validation.constraints.NotNull;

public record CompletionRequest(
        @NotNull(message = "完成状态不能为空")
        Boolean completed
) {
}
