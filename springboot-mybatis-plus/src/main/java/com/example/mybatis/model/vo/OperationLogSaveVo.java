package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 操作日志写入入参。
 */
@Data
@Schema(description = "操作日志写入参数")
public class OperationLogSaveVo {

    @NotBlank(message = "操作模块不能为空")
    @Schema(description = "操作模块")
    private String operationModule;

    @NotBlank(message = "操作类型不能为空")
    @Schema(description = "操作类型")
    private String operationType;

    @NotBlank(message = "操作详情不能为空")
    @Schema(description = "操作详情")
    private String operationDetail;

    @NotBlank(message = "操作人不能为空")
    @Schema(description = "操作人")
    private String operator;

    @Schema(description = "动态表名后缀，例如 202612；为空则写逻辑表")
    private String tableSuffix;
}
