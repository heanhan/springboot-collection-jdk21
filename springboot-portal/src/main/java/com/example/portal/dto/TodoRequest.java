package com.example.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record TodoRequest(
        @NotBlank(message = "待办标题不能为空")
        @Size(max = 200, message = "待办标题长度不能超过200")
        String title,
        @Size(max = 1000, message = "待办描述长度不能超过1000")
        String description,
        String priority,
        LocalDateTime dueDate
) {
}
