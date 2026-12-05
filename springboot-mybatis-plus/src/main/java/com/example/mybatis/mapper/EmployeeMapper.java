package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.mybatis.entity.Employee;
import com.example.mybatis.model.vo.EmployeeDetailVo;
import com.example.mybatis.model.vo.EmployeeQueryVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 员工 Mapper。
 *
 * <p>这里演示三类常见自定义 SQL：</p>
 * <ul>
 *     <li>多表 JOIN：员工表关联部门表。</li>
 *     <li>分页自定义 SQL：返回 {@code IPage<EmployeeDetailVo>}，分页插件会自动处理 count/limit。</li>
 *     <li>按主键查询详情：便于展示单个对象以及角色集合。</li>
 * </ul>
 */
@Mapper
public interface EmployeeMapper extends BaseBatchMapper<Employee> {

    /**
     * XML 关联查询分页。
     */
    IPage<EmployeeDetailVo> selectEmployeeDetailPage(IPage<EmployeeDetailVo> page,
                                                     @Param("query") EmployeeQueryVo query);

    /**
     * XML 关联查询单条详情。
     */
    EmployeeDetailVo selectEmployeeDetailById(@Param("id") Long id);

    /**
     * 统计在职员工数量，演示返回基本类型。
     */
    Long countOnJobEmployees(@Param("deptId") Long deptId);

    /**
     * 按部门查询员工姓名，演示简单投影查询。
     */
    List<String> selectNamesByDeptId(@Param("deptId") Long deptId);
}
