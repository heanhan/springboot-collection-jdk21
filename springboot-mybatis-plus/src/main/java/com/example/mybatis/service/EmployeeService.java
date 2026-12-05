package com.example.mybatis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.Employee;
import com.example.mybatis.model.vo.AssignRoleVo;
import com.example.mybatis.model.vo.EmployeeDetailVo;
import com.example.mybatis.model.vo.EmployeeQueryVo;
import com.example.mybatis.model.vo.EmployeeSaveVo;

import java.util.List;

/**
 * 员工服务。
 */
public interface EmployeeService extends IService<Employee> {

    /**
     * XML 多表分页查询。
     */
    IPage<EmployeeDetailVo> detailPage(EmployeeQueryVo query);

    /**
     * 员工详情，包含部门名称和角色列表。
     */
    EmployeeDetailVo detail(Long id);

    /**
     * 保存或更新员工。
     */
    Long saveEmployee(EmployeeSaveVo vo);

    /**
     * 使用自定义 SQL 注入器批量插入员工。
     */
    int batchInsertBySqlInjector(List<EmployeeSaveVo> list);

    /**
     * 给员工分配角色，演示中间表删除后再插入。
     */
    Boolean assignRoles(AssignRoleVo vo);

    /**
     * 统计在职员工数。
     */
    Long countOnJob(Long deptId);
}
