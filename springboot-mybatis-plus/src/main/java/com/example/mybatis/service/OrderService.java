package com.example.mybatis.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.mybatis.entity.Order;
import com.example.mybatis.model.vo.OrderCreateVo;
import com.example.mybatis.model.vo.OrderDetailVo;

import java.util.List;
import java.util.Map;

/**
 * 订单服务。
 */
public interface OrderService extends IService<Order> {

    OrderDetailVo createOrder(OrderCreateVo vo);

    OrderDetailVo detail(Long id);

    IPage<Order> pageByEmployee(long current, long size, Long employeeId);

    Boolean updateStatus(Long id, Integer statusCode, Integer version);

    List<Map<String, Object>> statsByEmployee(Long employeeId);
}
