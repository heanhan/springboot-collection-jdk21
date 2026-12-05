package com.example.mybatis.model.vo;

import com.example.mybatis.enums.EmployeeStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 员工新增/修改入参。
 */
@Data
@Schema(description = "员工保存参数")
public class EmployeeSaveVo {

    @Schema(description = "员工 id，新增时不传，修改时必传")
    private Long id;

    @NotBlank(message = "工号不能为空")
    @Schema(description = "工号")
    private String empNo;

    @NotBlank(message = "姓名不能为空")
    @Schema(description = "姓名")
    private String name;

    @Schema(description = "部门 id")
    private Long deptId;

    @Schema(description = "薪资")
    private BigDecimal salary;

    @Schema(description = "员工状态")
    private EmployeeStatus status;

    @Schema(description = "扩展信息，会写入 MySQL json 字段")
    private Map<String, Object> extraInfo;
}
