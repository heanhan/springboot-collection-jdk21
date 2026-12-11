package com.example.sharding.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;

/**
 * 旅游订单明细（与订单主表构成<b>绑定表</b>）
 *
 * <p>分片规则与 {@link TravelOrder} 同构：分库键同样是 {@code userId}，
 * 分表键 {@code orderId} 的取值等于主表的 {@code id}，算法同为 {@code MOD 2}。
 * 于是「同一个订单」和「它的所有明细」必然落在同一个分库的同一张分表里。
 *
 * <p>这正是 {@code bindingTables} 生效的前提：绑定表组内的表分片规则一致，
 * 关联查询时按分片下标一一对齐，避免 {@code t_travel_order_0 JOIN t_travel_order_item_1} 这类无意义组合。
 */
@Getter
@Setter
@ToString(callSuper = true)
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel_order_item")
public class TravelOrderItem extends BaseEntity {

    /**
     * 所属订单ID，分表键（与主表 id 同值）
     */
    private Long orderId;

    /**
     * 下单用户ID，分库键
     */
    private Long userId;

    /**
     * 出行人姓名
     */
    private String travelerName;

    /**
     * 出行人证件号
     */
    private String travelerIdCard;

    /**
     * 单价
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal price;
}
