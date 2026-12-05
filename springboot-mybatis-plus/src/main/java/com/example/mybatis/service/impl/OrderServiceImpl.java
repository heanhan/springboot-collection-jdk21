package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exceptins.BizException;
import com.example.mybatis.entity.Employee;
import com.example.mybatis.entity.Order;
import com.example.mybatis.entity.OrderItem;
import com.example.mybatis.entity.Product;
import com.example.mybatis.enums.OrderStatus;
import com.example.mybatis.mapper.EmployeeMapper;
import com.example.mybatis.mapper.OrderItemMapper;
import com.example.mybatis.mapper.OrderMapper;
import com.example.mybatis.mapper.ProductMapper;
import com.example.mybatis.model.vo.OrderCreateVo;
import com.example.mybatis.model.vo.OrderDetailVo;
import com.example.mybatis.model.vo.OrderItemCreateVo;
import com.example.mybatis.service.OrderService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单服务实现。
 *
 * <p>这是“主从表事务”示例。一次下单至少要处理：</p>
 * <ul>
 *     <li>查询员工是否存在。</li>
 *     <li>查询商品并扣库存。</li>
 *     <li>保存订单主表，拿到自增主键。</li>
 *     <li>根据主键保存订单明细。</li>
 * </ul>
 *
 * <p>这些步骤必须放在同一个事务中。任何一步失败，前面的订单头和明细都不能残留。</p>
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class OrderServiceImpl extends ServiceImpl<OrderMapper, Order> implements OrderService {

    @Resource
    private OrderMapper orderMapper;

    @Resource
    private OrderItemMapper orderItemMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private EmployeeMapper employeeMapper;

    @Override
    public OrderDetailVo createOrder(OrderCreateVo vo) {
        if (vo == null || CollectionUtils.isEmpty(vo.getItems())) {
            throw new BizException("订单明细不能为空");
        }
        Employee employee = employeeMapper.selectById(vo.getEmployeeId());
        if (employee == null) {
            throw new BizException("下单员工不存在");
        }

        Order order = new Order();
        order.setOrderNo(buildOrderNo());
        order.setEmployeeId(vo.getEmployeeId());
        order.setTotalAmount(BigDecimal.ZERO);
        order.setStatus(OrderStatus.UNPAID);
        orderMapper.insert(order);

        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemCreateVo itemVo : vo.getItems()) {
            Product product = productMapper.selectById(itemVo.getProductId());
            if (product == null) {
                throw new BizException("商品不存在：" + itemVo.getProductId());
            }
            if (product.getStock() < itemVo.getQuantity()) {
                throw new BizException("商品库存不足：" + product.getProductName());
            }
            int deducted = productMapper.deductStock(product.getId(), itemVo.getQuantity());
            if (deducted == 0) {
                throw new BizException("库存扣减失败：" + product.getProductName());
            }

            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setProductId(product.getId());
            item.setPrice(product.getPrice());
            item.setQuantity(itemVo.getQuantity());
            orderItemMapper.insert(item);
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(itemVo.getQuantity())));
        }

        order.setTotalAmount(total);
        int updated = orderMapper.updateById(order);
        if (updated == 0) {
            throw new BizException("订单金额更新失败");
        }
        return detail(order.getId());
    }

    @Override
    public OrderDetailVo detail(Long id) {
        OrderDetailVo detail = orderMapper.selectOrderDetailById(id);
        if (detail == null) {
            throw new BizException("订单不存在");
        }
        return detail;
    }

    @Override
    public IPage<Order> pageByEmployee(long current, long size, Long employeeId) {
        Page<Order> page = new Page<>(current, size);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(employeeId != null, Order::getEmployeeId, employeeId)
                .orderByDesc(Order::getId);
        return orderMapper.selectPage(page, wrapper);
    }

    @Override
    public Boolean updateStatus(Long id, Integer statusCode, Integer version) {
        OrderStatus status = parseOrderStatus(statusCode);
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BizException("订单不存在");
        }
        if (version != null && !Objects.equals(order.getVersion(), version)) {
            throw new BizException("订单版本冲突，请刷新后重试");
        }
        order.setStatus(status);
        if (status == OrderStatus.PAID && order.getPayTime() == null) {
            order.setPayTime(LocalDateTime.now());
        }
        boolean updated = updateById(order);
        if (!updated) {
            throw new BizException("订单状态更新失败，可能是并发冲突");
        }
        return true;
    }

    @Override
    public List<Map<String, Object>> statsByEmployee(Long employeeId) {
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(employeeId != null, Order::getEmployeeId, employeeId));
        Map<OrderStatus, long[]> countMap = new LinkedHashMap<>();
        Map<OrderStatus, BigDecimal> amountMap = new LinkedHashMap<>();
        for (Order order : orders) {
            OrderStatus status = order.getStatus() == null ? OrderStatus.UNPAID : order.getStatus();
            countMap.computeIfAbsent(status, key -> new long[1])[0]++;
            BigDecimal currentAmount = amountMap.getOrDefault(status, BigDecimal.ZERO);
            BigDecimal amount = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
            amountMap.put(status, currentAmount.add(amount));
        }
        return countMap.entrySet().stream().map(entry -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("statusCode", entry.getKey().getCode());
            row.put("statusLabel", entry.getKey().getLabel());
            row.put("orderCount", entry.getValue()[0]);
            row.put("totalAmount", amountMap.getOrDefault(entry.getKey(), BigDecimal.ZERO));
            return row;
        }).toList();
    }

    private OrderStatus parseOrderStatus(Integer statusCode) {
        if (statusCode == null) {
            throw new BizException("订单状态不能为空");
        }
        for (OrderStatus value : OrderStatus.values()) {
            if (value.getCode().equals(statusCode)) {
                return value;
            }
        }
        throw new BizException("非法订单状态：" + statusCode);
    }

    private String buildOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "ORD" + time + ThreadLocalRandom.current().nextInt(1000, 9999);
    }
}
