package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 员工角色分配入参。
 */
@Data
@Schema(description = "员工角色分配参数")
public class AssignRoleVo {

    @NotNull(message = "员工 id 不能为空")
    @Schema(description = "员工 id")
    private Long employeeId;

    @NotEmpty(message = "角色 id 列表不能为空")
    @Schema(description = "角色 id 列表")
    private List<Long> roleIds;
}
