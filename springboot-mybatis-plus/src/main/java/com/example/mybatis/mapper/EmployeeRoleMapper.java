package com.example.mybatis.mapper;

import com.example.mybatis.entity.EmployeeRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 员工角色中间表 Mapper。
 *
 * <p>中间表虽然字段少，也建议单独建 Mapper：这样“分配角色、回收角色”这类关联操作可以集中管理。</p>
 */
@Mapper
public interface EmployeeRoleMapper extends BaseBatchMapper<EmployeeRole> {
}
