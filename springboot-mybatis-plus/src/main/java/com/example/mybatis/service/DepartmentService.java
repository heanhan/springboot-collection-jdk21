package com.example.mybatis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.Department;
import com.example.mybatis.model.vo.DepartmentCountVo;
import com.example.mybatis.model.vo.DepartmentTreeVo;

import java.util.List;

/**
 * 部门服务。
 */
public interface DepartmentService extends IService<Department> {

    /**
     * 构造部门树。
     */
    List<DepartmentTreeVo> tree();

    /**
     * XML 分页查询。
     */
    IPage<Department> pageDept(long current, long size, String keyword);

    /**
     * 部门人数和平均薪资统计。
     */
    List<DepartmentCountVo> countEmployees(String keyword);
}
