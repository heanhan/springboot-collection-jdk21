package com.example.portal.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待办新增/更新入参。
 */
@Data
public class TodoRequest {

    /** 更新时必填，新增时留空 */
    private Long id;

    @NotBlank(message = "待办标题不能为空")
    @Size(max = 200, message = "待办标题长度不能超过200")
    private String title;

    @Size(max = 1000, message = "待办描述长度不能超过1000")
    private String description;

    private String priority;

    private LocalDateTime dueDate;
}
