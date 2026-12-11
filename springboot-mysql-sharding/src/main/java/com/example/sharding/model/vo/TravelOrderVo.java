package com.example.sharding.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单出参
 *
 * <p>{@code travelName}/{@code destination} 来自与广播表 t_travel 的关联查询，
 * {@code items} 来自与绑定表 t_travel_order_item 的关联查询，
 * {@code routeHint} 是本接口给出的路由预期说明——学习时把它和日志里的 Actual SQL 对照看。
 */
@Data
public class TravelOrderVo {

    /**
     * 订单 ID：由 ShardingSphere 的 SNOWFLAKE 主键策略生成（分片表不能用数据库自增）
     */
    private Long id;

    /**
     * 用户 ID（分库键）
     */
    private Long userId;

    /**
     * 旅游产品 ID
     */
    private Long travelId;

    /**
     * 产品名称（来自广播表 JOIN）
     */
    private String travelName;

    /**
     * 目的地（来自广播表 JOIN）
     */
    private String destination;

    /**
     * 出行日期
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate travelDate;

    /**
     * 订单总额
     */
    private BigDecimal totalAmount;

    /**
     * 订单状态
     */
    private String orderStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 压测标记（影子库场景使用）
     */
    private String stressTag;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    /**
     * 订单明细（绑定表 JOIN 结果）
     */
    private List<TravelOrderItemVo> items;

    /**
     * 路由预期说明，例如「预期命中 ds_1.t_travel_order_1，共 1 条 Actual SQL」
     */
    private String routeHint;
}
