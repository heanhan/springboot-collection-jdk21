package com.example.mybatis.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.common.result.ResultBody;
import com.example.mybatis.entity.Order;
import com.example.mybatis.model.vo.OrderCreateVo;
import com.example.mybatis.model.vo.OrderDetailVo;
import com.example.mybatis.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 订单示例：主从表事务、嵌套结果、状态流转和统计。
 */
@Tag(name = "订单管理-主从表事务")
@Validated
@RestController
@RequestMapping("/tutorial/order")
public class OrderController {

    @Resource
    private OrderService orderService;

    @Operation(summary = "创建订单，主从表事务")
    @PostMapping("/create")
    public ResultBody<OrderDetailVo> create(@RequestBody @Validated OrderCreateVo vo) {
        return ResultBody.success(orderService.createOrder(vo));
    }

    @Operation(summary = "订单详情，XML 嵌套结果")
    @GetMapping("/detail")
    public ResultBody<OrderDetailVo> detail(@RequestParam Long id) {
        return ResultBody.success(orderService.detail(id));
    }

    @Operation(summary = "分页查询订单")
    @GetMapping("/page")
    public ResultBody<IPage<Order>> page(@RequestParam(defaultValue = "1") long current,
                                         @RequestParam(defaultValue = "10") long size,
                                         @RequestParam(required = false) Long employeeId) {
        return ResultBody.success(orderService.pageByEmployee(current, size, employeeId));
    }

    @Operation(summary = "更新订单状态，演示乐观锁")
    @PostMapping("/status")
    public ResultBody<Boolean> updateStatus(@RequestParam Long id,
                                            @RequestParam Integer status,
                                            @RequestParam(required = false) Integer version) {
        return ResultBody.success(orderService.updateStatus(id, status, version));
    }

    @Operation(summary = "员工订单统计")
    @GetMapping("/stats")
    public ResultBody<List<Map<String, Object>>> stats(@RequestParam(required = false) Long employeeId) {
        return ResultBody.success(orderService.statsByEmployee(employeeId));
    }
}
