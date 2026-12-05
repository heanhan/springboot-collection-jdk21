package com.example.mybatis.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 订单明细表。
 *
 * <p>MyBatis-Plus 没有内置“主子表自动保存”能力。本示例在 service 层显式保存 {@link Order}
 * 后拿到主键，再批量保存 {@link OrderItem}，这是最通用、最容易迁移的做法。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("mp_order_item")
public class OrderItem extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long productId;

    private BigDecimal price;

    private Integer quantity;
}
