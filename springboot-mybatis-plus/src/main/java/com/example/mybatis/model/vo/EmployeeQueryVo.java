package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 员工复杂查询条件。
 *
 * <p>这个对象专门用于演示“动态条件 + 分页 + 多表关联”。字段都为可选，空值表示不参与过滤。</p>
 */
@Data
@Schema(description = "员工查询条件")
public class EmployeeQueryVo {

    @Schema(description = "姓名或工号关键字")
    private String keyword;

    @Schema(description = "部门 id")
    private Long deptId;

    @Schema(description = "员工状态 code：0 待入职，1 在职，2 离职")
    private Integer statusCode;

    @Schema(description = "最小薪资")
    private BigDecimal minSalary;

    @Schema(description = "最大薪资")
    private BigDecimal maxSalary;

    @Schema(description = "是否按薪资倒序")
    private Boolean salaryDesc = true;

    @Schema(description = "当前页")
    private Long current = 1L;

    @Schema(description = "每页条数")
    private Long size = 10L;
}
