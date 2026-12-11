package com.example.sharding.model.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细出参
 */
@Data
public class TravelOrderItemVo {

    /**
     * 明细 ID：SNOWFLAKE 主键策略生成，按 order_id 分表
     */
    private Long id;

    /**
     * 所属订单 ID（分表键）
     */
    private Long orderId;

    /**
     * 所属用户 ID（分库键）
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
     * 单人价格
     */
    private BigDecimal price;
}
