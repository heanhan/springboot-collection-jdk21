package com.example.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record AnnouncementSaveRequest(
        @NotBlank(message = "公告标题不能为空")
        @Size(max = 200, message = "公告标题长度不能超过200")
        String title,
        @NotBlank(message = "公告内容不能为空")
        @Size(max = 5000, message = "公告内容长度不能超过5000")
        String content,
        String type,
        String level,
        Integer status,
        Integer pinned,
        LocalDateTime publishTime,
        LocalDateTime expireTime
) {
}
