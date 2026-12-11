package com.example.sharding.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 创建订单入参 —— 演示「一次保存写入多张物理表」
 *
 * <p>订单主表按 user_id 分库、按 id 分表；明细表按 user_id 分库、按 order_id 分表。
 * 保存时两条链路都会走 ShardingSphere 的路由：
 * <br>1）INSERT t_travel_order 时由 SNOWFLAKE 主键策略生成 id（所以入参不传 id）；
 * <br>2）明细的 orderId 必须等于刚生成的订单 id，才能与主表落到同下标的分表（绑定表前提）。
 */
@Data
public class TravelOrderCreateDto {

    /**
     * 用户 ID：分库键，必填。缺失时库路由无法裁剪，会广播到全部数据源
     */
    @NotNull(message = "用户 ID 不能为空（分库键）")
    private Long userId;

    /**
     * 旅游产品 ID：关联广播表 t_travel
     */
    @NotNull(message = "旅游产品 ID 不能为空")
    private Long travelId;

    /**
     * 出行日期：普通列，故意不作为分片键，用于演示「按时间范围查询必然全路由」
     */
    @NotNull(message = "出行日期不能为空")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate travelDate;

    /**
     * 订单总额
     */
    @DecimalMin(value = "0.01", message = "订单总额必须大于 0")
    private BigDecimal totalAmount;

    /**
     * 订单状态，取值见 OrderStatus
     */
    private String orderStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 压测标记：影子库场景使用，"1" 表示压测流量会被写入影子库
     */
    private String stressTag;

    /**
     * 订单明细：至少一条，用于演示绑定表 JOIN
     */
    @NotEmpty(message = "订单明细不能为空")
    @Valid
    private List<TravelOrderItemDto> items;
}
