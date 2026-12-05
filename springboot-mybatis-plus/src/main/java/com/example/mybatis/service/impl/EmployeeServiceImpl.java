package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exceptins.BizException;
import com.example.mybatis.entity.Employee;
import com.example.mybatis.entity.EmployeeRole;
import com.example.mybatis.entity.Role;
import com.example.mybatis.enums.EmployeeStatus;
import com.example.mybatis.mapper.EmployeeMapper;
import com.example.mybatis.mapper.EmployeeRoleMapper;
import com.example.mybatis.mapper.RoleMapper;
import com.example.mybatis.model.vo.AssignRoleVo;
import com.example.mybatis.model.vo.EmployeeDetailVo;
import com.example.mybatis.model.vo.EmployeeQueryVo;
import com.example.mybatis.model.vo.EmployeeSaveVo;
import com.example.mybatis.service.EmployeeService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 员工服务实现。
 *
 * <p>这里集中演示：</p>
 * <ul>
 *     <li>IService 的自动填充、批量、逻辑删除。</li>
 *     <li>XML 多表分页。</li>
 *     <li>JSON TypeHandler 写 Map。</li>
 *     <li>自定义 SQL 注入器的 {@code insertBatchSomeColumn}。</li>
 *     <li>RBAC 中间表删除再插入。</li>
 * </ul>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class EmployeeServiceImpl extends ServiceImpl<EmployeeMapper, Employee> implements EmployeeService {

    @Resource
    private EmployeeMapper employeeMapper;

    @Resource
    private EmployeeRoleMapper employeeRoleMapper;

    @Resource
    private RoleMapper roleMapper;

    @Override
    public IPage<EmployeeDetailVo> detailPage(EmployeeQueryVo query) {
        EmployeeQueryVo safeQuery = query == null ? new EmployeeQueryVo() : query;
        long current = safeQuery.getCurrent() == null ? 1L : safeQuery.getCurrent();
        long size = safeQuery.getSize() == null ? 10L : safeQuery.getSize();
        Page<EmployeeDetailVo> page = new Page<>(current, size);
        IPage<EmployeeDetailVo> result = employeeMapper.selectEmployeeDetailPage(page, safeQuery);
        result.getRecords().forEach(this::fillRoleNames);
        return result;
    }

    @Override
    public EmployeeDetailVo detail(Long id) {
        EmployeeDetailVo detail = employeeMapper.selectEmployeeDetailById(id);
        if (detail != null) {
            fillRoleNames(detail);
        }
        return detail;
    }

    @Override
    public Long saveEmployee(EmployeeSaveVo vo) {
        Employee employee = new Employee();
        BeanUtils.copyProperties(vo, employee);
        if (employee.getStatus() == null) {
            employee.setStatus(EmployeeStatus.PROBATION);
        }
        saveOrUpdate(employee);
        return employee.getId();
    }

    @Override
    public int batchInsertBySqlInjector(List<EmployeeSaveVo> list) {
        if (CollectionUtils.isEmpty(list)) {
            throw new BizException("批量插入列表不能为空");
        }
        List<Employee> employees = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (EmployeeSaveVo vo : list) {
            Employee employee = new Employee();
            BeanUtils.copyProperties(vo, employee);
            employee.setId(null);
            employee.setStatus(employee.getStatus() == null ? EmployeeStatus.PROBATION : employee.getStatus());
            employee.setCreateTime(now);
            employee.setUpdateTime(now);
            employee.setCreateBy("tutorial");
            employee.setUpdateBy("tutorial");
            employee.setDeleted(0);
            employee.setVersion(0);
            employees.add(employee);
        }
        return employeeMapper.insertBatchSomeColumn(employees);
    }

    @Override
    public Boolean assignRoles(AssignRoleVo vo) {
        if (vo == null || vo.getEmployeeId() == null || CollectionUtils.isEmpty(vo.getRoleIds())) {
            throw new BizException("员工 id 和角色 id 列表不能为空");
        }
        List<Long> roleIds = vo.getRoleIds().stream().filter(Objects::nonNull).distinct().toList();
        if (roleIds.isEmpty()) {
            throw new BizException("角色 id 列表不能为空");
        }
        long existsRoleCount = roleMapper.selectCount(new LambdaQueryWrapper<Role>().in(Role::getId, roleIds));
        if (existsRoleCount != roleIds.size()) {
            throw new BizException("存在无效角色 id");
        }

        // 先删除旧关系，再插入新关系。这里演示逻辑删除后的中间表维护方式。
        employeeRoleMapper.delete(new LambdaQueryWrapper<EmployeeRole>().eq(EmployeeRole::getEmployeeId, vo.getEmployeeId()));
        LocalDateTime now = LocalDateTime.now();
        List<EmployeeRole> relations = roleIds.stream().map(roleId -> {
            EmployeeRole relation = new EmployeeRole();
            relation.setEmployeeId(vo.getEmployeeId());
            relation.setRoleId(roleId);
            relation.setCreateTime(now);
            relation.setUpdateTime(now);
            relation.setCreateBy("tutorial");
            relation.setUpdateBy("tutorial");
            relation.setDeleted(0);
            relation.setVersion(0);
            return relation;
        }).collect(Collectors.toList());
        return employeeRoleMapper.insertBatchSomeColumn(relations) > 0;
    }

    @Override
    public Long countOnJob(Long deptId) {
        Long count = employeeMapper.countOnJobEmployees(deptId);
        return count == null ? 0L : count;
    }

    private void fillRoleNames(EmployeeDetailVo detail) {
        List<Role> roles = roleMapper.selectRolesByEmployeeId(detail.getId());
        detail.setRoleNames(roles.stream().map(Role::getRoleName).collect(Collectors.toList()));
        if (detail.getStatus() != null) {
            detail.setStatusLabel(detail.getStatus().getLabel());
        }
    }
}
