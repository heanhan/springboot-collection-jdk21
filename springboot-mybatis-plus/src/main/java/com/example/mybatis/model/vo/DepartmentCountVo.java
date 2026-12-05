package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 部门员工统计视图，用于演示 XML 聚合查询。
 */
@Data
@Schema(description = "部门员工统计")
public class DepartmentCountVo {

    @Schema(description = "部门 id")
    private Long deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "员工数量")
    private Long employeeCount;

    @Schema(description = "平均薪资")
    private BigDecimal avgSalary;
}
