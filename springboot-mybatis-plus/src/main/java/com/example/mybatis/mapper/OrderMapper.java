package com.example.mybatis.mapper;

import com.example.mybatis.entity.Order;
import com.example.mybatis.model.vo.OrderDetailVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单 Mapper。
 */
@Mapper
public interface OrderMapper extends BaseBatchMapper<Order> {

    /**
     * 使用嵌套结果一次性查询订单主表和明细表。
     */
    OrderDetailVo selectOrderDetailById(@Param("id") Long id);

    /**
     * 查询某员工的订单摘要，演示主表列表查询。
     */
    List<Order> selectByEmployeeId(@Param("employeeId") Long employeeId);
}
