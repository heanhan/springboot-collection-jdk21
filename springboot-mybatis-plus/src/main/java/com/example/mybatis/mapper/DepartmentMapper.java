package com.example.mybatis.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.mybatis.entity.Department;
import com.example.mybatis.model.vo.DepartmentCountVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 部门 Mapper。
 *
 * <p>除了继承 BaseMapper，这里额外演示 XML 查询：按名称模糊查询、统计部门人数。</p>
 */
@Mapper
public interface DepartmentMapper extends BaseBatchMapper<Department> {

    /**
     * XML 分页查询部门。
     */
    IPage<Department> selectDeptPage(IPage<Department> page, @Param("keyword") String keyword);

    /**
     * XML 聚合统计部门人数和平均薪资。
     */
    List<DepartmentCountVo> selectWithEmployeeCount(@Param("keyword") String keyword);
}
