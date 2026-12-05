package com.example.mybatis.mapper;

import com.example.mybatis.entity.Role;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 角色 Mapper。
 */
@Mapper
public interface RoleMapper extends BaseBatchMapper<Role> {

    /**
     * 多对多查询：通过中间表查询某员工拥有的角色。
     */
    List<Role> selectRolesByEmployeeId(@Param("employeeId") Long employeeId);
}
