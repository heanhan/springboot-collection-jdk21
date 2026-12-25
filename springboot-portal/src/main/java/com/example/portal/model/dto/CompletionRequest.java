package com.example.portal.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 待办完成状态入参。
 */
@Data
public class CompletionRequest {

    /** 待办主键，路径已带 id 时可不传 */
    private Long id;

    @NotNull(message = "完成状态不能为空")
    private Boolean completed;
}
