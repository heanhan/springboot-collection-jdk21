package com.example.portal.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 上下架状态变更入参。
 */
@Data
public class StatusRequest {

    /** 目标记录主键 */
    private Long id;

    @NotNull(message = "状态不能为空")
    private Integer status;
}
