package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 租户账号保存入参。
 */
@Data
@Schema(description = "租户账号保存参数")
public class TenantAccountSaveVo {

    @NotBlank(message = "账号编号不能为空")
    @Schema(description = "账号编号")
    private String accountNo;

    @NotBlank(message = "账号名称不能为空")
    @Schema(description = "账号名称")
    private String accountName;
}
