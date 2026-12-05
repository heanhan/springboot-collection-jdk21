package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.Employee;
import com.example.mybatis.model.vo.AssignRoleVo;
import com.example.mybatis.model.vo.EmployeeDetailVo;
import com.example.mybatis.model.vo.EmployeeQueryVo;
import com.example.mybatis.model.vo.EmployeeSaveVo;
import com.example.mybatis.service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 员工示例：枚举、JSON、批量、自定义 SQL、RBAC。
 */
@Tag(name = "员工管理-JSON/枚举/批量/RBAC")
@Validated
@RestController
@RequestMapping("/tutorial/employee")
public class EmployeeController {

    @Resource
    private EmployeeService employeeService;

    @Operation(summary = "新增或更新员工")
    @PostMapping("/save")
    public ResultBody<Long> save(@RequestBody @Validated EmployeeSaveVo vo) {
        return ResultBody.success(employeeService.saveEmployee(vo));
    }

    @Operation(summary = "列表查询，演示 LambdaQueryWrapper")
    @GetMapping("/list")
    public ResultBody<List<Employee>> list(@RequestParam(required = false) Long deptId,
                                           @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<Employee>()
                .eq(deptId != null, Employee::getDeptId, deptId)
                .and(keyword != null && !keyword.isBlank(), q -> q.like(Employee::getName, keyword)
                        .or().like(Employee::getEmpNo, keyword))
                .orderByDesc(Employee::getId);
        return ResultBody.success(employeeService.list(wrapper));
    }

    @Operation(summary = "XML 多表分页查询")
    @PostMapping("/detailPage")
    public ResultBody<IPage<EmployeeDetailVo>> detailPage(@RequestBody EmployeeQueryVo query) {
        return ResultBody.success(employeeService.detailPage(query));
    }

    @Operation(summary = "员工详情，包含部门和角色")
    @GetMapping("/detail")
    public ResultBody<EmployeeDetailVo> detail(@RequestParam Long id) {
        return ResultBody.success(employeeService.detail(id));
    }

    @Operation(summary = "insertBatchSomeColumn 批量插入员工")
    @PostMapping("/batch")
    public ResultBody<Integer> batch(@RequestBody @Validated List<EmployeeSaveVo> list) {
        return ResultBody.success(employeeService.batchInsertBySqlInjector(list));
    }

    @Operation(summary = "分配员工角色")
    @PostMapping("/assignRoles")
    public ResultBody<Boolean> assignRoles(@RequestBody @Validated AssignRoleVo vo) {
        return ResultBody.success(employeeService.assignRoles(vo));
    }

    @Operation(summary = "统计在职员工")
    @GetMapping("/countOnJob")
    public ResultBody<Long> countOnJob(@RequestParam(required = false) Long deptId) {
        return ResultBody.success(employeeService.countOnJob(deptId));
    }
}
