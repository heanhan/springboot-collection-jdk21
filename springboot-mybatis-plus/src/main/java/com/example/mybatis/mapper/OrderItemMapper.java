package com.example.mybatis.mapper;

import com.example.mybatis.entity.OrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单明细 Mapper。
 */
@Mapper
public interface OrderItemMapper extends BaseBatchMapper<OrderItem> {

    /**
     * 根据订单 id 查询明细。
     */
    List<OrderItem> selectByOrderId(@Param("orderId") Long orderId);
}
