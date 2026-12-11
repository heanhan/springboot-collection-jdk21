package com.example.sharding.model.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单统计出参 —— 演示跨分片聚合（COUNT / SUM / GROUP BY）的归并过程
 */
@Data
public class OrderStatisticsVo {

    /**
     * 分库键
     */
    private Long userId;

    /**
     * 订单数：各分片 COUNT 后由归并引擎求和
     */
    private Long orderCount;

    /**
     * 金额合计：各分片 SUM 后累加；注意分片返回的 SUM 可能是 BigDecimal 或 Double，
     * Service 层做了统一转换（见 TravelOrderServiceImpl#toBigDecimal）
     */
    private BigDecimal totalAmount;

    /**
     * 路由说明：本次聚合命中了几个节点、产生了多少条 SQL
     */
    private String routeHint;
}
