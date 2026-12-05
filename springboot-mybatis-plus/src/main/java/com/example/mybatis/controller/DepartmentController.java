package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.Department;
import com.example.mybatis.model.vo.DepartmentCountVo;
import com.example.mybatis.model.vo.DepartmentTreeVo;
import com.example.mybatis.service.DepartmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 部门示例：树形结构、分页、XML 聚合统计。
 */
@Tag(name = "部门管理-XML与树形结构")
@Validated
@RestController
@RequestMapping("/tutorial/department")
public class DepartmentController {

    @Resource
    private DepartmentService departmentService;

    @Operation(summary = "新增或更新部门")
    @PostMapping("/save")
    public ResultBody<Long> save(@RequestBody Department department) {
        department.setVersion(department.getVersion() == null ? 0 : department.getVersion());
        departmentService.saveOrUpdate(department);
        return ResultBody.success(department.getId());
    }

    @Operation(summary = "删除部门，演示逻辑删除")
    @DeleteMapping("/{id}")
    public ResultBody<Boolean> delete(@PathVariable Long id) {
        return ResultBody.success(departmentService.removeById(id));
    }

    @Operation(summary = "部门树")
    @GetMapping("/tree")
    public ResultBody<List<DepartmentTreeVo>> tree() {
        return ResultBody.success(departmentService.tree());
    }

    @Operation(summary = "XML 分页查询部门")
    @GetMapping("/page")
    public ResultBody<IPage<Department>> page(@RequestParam(defaultValue = "1") long current,
                                              @RequestParam(defaultValue = "10") long size,
                                              @RequestParam(required = false) String keyword) {
        return ResultBody.success(departmentService.pageDept(current, size, keyword));
    }

    @Operation(summary = "部门员工统计")
    @GetMapping("/count")
    public ResultBody<List<DepartmentCountVo>> count(@RequestParam(required = false) String keyword) {
        return ResultBody.success(departmentService.countEmployees(keyword));
    }
}
