package com.example.mybatis.model.vo;

import com.example.mybatis.enums.EmployeeStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 员工详情视图。
 *
 * <p>这里不是数据库实体，而是面向接口的展示模型：多表字段和统计字段可以放在一起，
 * 避免为了页面展示去修改实体类。</p>
 */
@Data
@Schema(description = "员工详情")
public class EmployeeDetailVo {

    @Schema(description = "员工 id")
    private Long id;

    @Schema(description = "工号")
    private String empNo;

    @Schema(description = "姓名")
    private String name;

    @Schema(description = "部门 id")
    private Long deptId;

    @Schema(description = "部门名称，来自关联查询")
    private String deptName;

    @Schema(description = "薪资")
    private BigDecimal salary;

    @Schema(description = "员工状态")
    private EmployeeStatus status;

    @Schema(description = "状态中文说明")
    private String statusLabel;

    @Schema(description = "扩展 JSON 信息")
    private Map<String, Object> extraInfo;

    @Schema(description = "乐观锁版本号")
    private Integer version;

    @Schema(description = "角色名称列表")
    private List<String> roleNames;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
