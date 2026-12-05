package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.mybatis.entity.Department;
import com.example.mybatis.mapper.DepartmentMapper;
import com.example.mybatis.model.vo.DepartmentCountVo;
import com.example.mybatis.model.vo.DepartmentTreeVo;
import com.example.mybatis.service.DepartmentService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 部门服务实现。
 *
 * <p>树形结构是新手常见需求。MyBatis-Plus 只负责把表数据查出来，真正的“父子组装”属于业务逻辑。
 * 本实现一次查询全部部门，再用 Map 组装树，适合部门数量不大的组织树场景。</p>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class DepartmentServiceImpl extends ServiceImpl<DepartmentMapper, Department> implements DepartmentService {

    @Resource
    private DepartmentMapper departmentMapper;

    @Override
    public List<DepartmentTreeVo> tree() {
        List<Department> departments = departmentMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Department>()
                        .orderByAsc(Department::getParentId)
                        .orderByAsc(Department::getId)
        );
        Map<Long, DepartmentTreeVo> nodeMap = new LinkedHashMap<>();
        for (Department department : departments) {
            DepartmentTreeVo node = new DepartmentTreeVo();
            BeanUtils.copyProperties(department, node);
            nodeMap.put(department.getId(), node);
        }

        List<DepartmentTreeVo> roots = new ArrayList<>();
        for (DepartmentTreeVo node : nodeMap.values()) {
            Long parentId = node.getParentId();
            if (parentId == null || parentId == 0L) {
                roots.add(node);
                continue;
            }
            DepartmentTreeVo parent = nodeMap.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    public IPage<Department> pageDept(long current, long size, String keyword) {
        Page<Department> page = new Page<>(current, size);
        return departmentMapper.selectDeptPage(page, keyword);
    }

    @Override
    public List<DepartmentCountVo> countEmployees(String keyword) {
        return departmentMapper.selectWithEmployeeCount(keyword);
    }
}
