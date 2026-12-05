package com.example.mybatis.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.Role;

import java.util.List;

/**
 * 角色服务。
 */
public interface RoleService extends IService<Role> {

    List<Role> listByEmployeeId(Long employeeId);
}
