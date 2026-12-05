package com.example.mybatis.controller;

import com.example.common.result.ResultBody;
import com.example.mybatis.entity.Role;
import com.example.mybatis.service.RoleService;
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

@Tag(name = "角色管理-RBAC")
@Validated
@RestController
@RequestMapping("/tutorial/role")
public class RoleController {

    @Resource
    private RoleService roleService;

    @Operation(summary = "新增或更新角色")
    @PostMapping("/save")
    public ResultBody<Long> save(@RequestBody Role role) {
        role.setVersion(role.getVersion() == null ? 0 : role.getVersion());
        roleService.saveOrUpdate(role);
        return ResultBody.success(role.getId());
    }

    @Operation(summary = "查询全部角色")
    @GetMapping("/list")
    public ResultBody<List<Role>> list() {
        return ResultBody.success(roleService.list());
    }

    @Operation(summary = "按员工查询角色")
    @GetMapping("/listByEmployee")
    public ResultBody<List<Role>> listByEmployee(@RequestParam Long employeeId) {
        return ResultBody.success(roleService.listByEmployeeId(employeeId));
    }
}
