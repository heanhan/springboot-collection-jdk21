package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 部门树节点。
 *
 * <p>MyBatis-Plus 本身没有“树形查询”能力，本示例先用一次查全量 + Java 组装树，
 * 这是小数据量部门树最常见、也最容易理解的实现方式。</p>
 */
@Data
@Schema(description = "部门树节点")
public class DepartmentTreeVo {

    @Schema(description = "部门 id")
    private Long id;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "父部门 id")
    private Long parentId;

    @Schema(description = "负责人")
    private String leader;

    @Schema(description = "子部门")
    private List<DepartmentTreeVo> children = new ArrayList<>();
}
