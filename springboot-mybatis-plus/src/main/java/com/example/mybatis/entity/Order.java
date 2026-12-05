package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.mybatis.enums.OrderStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单主表。
 *
 * <p>订单是 MyBatis-Plus 学习中最常见的业务例子，因为它可以串起多个能力：</p>
 * <ul>
 *     <li>主从表事务：订单头和订单明细要在同一个 service 事务里保存。</li>
 *     <li>分页查询：按状态、时间范围、金额区间查订单。</li>
 *     <li>乐观锁：并发修改订单状态。</li>
 *     <li>逻辑删除：订单默认只标记删除，真实数据保留用于审计。</li>
 * </ul>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_order")
public class Order extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long employeeId;

    private BigDecimal totalAmount;

    private OrderStatus status;

    private LocalDateTime payTime;
}
