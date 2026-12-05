package com.example.mybatis.model.vo;

import com.example.mybatis.entity.OrderItem;
import com.example.mybatis.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情视图，演示主从表嵌套结果。
 */
@Data
@Schema(description = "订单详情")
public class OrderDetailVo {

    @Schema(description = "订单 id")
    private Long id;

    @Schema(description = "订单号")
    private String orderNo;

    @Schema(description = "下单员工 id")
    private Long employeeId;

    @Schema(description = "员工姓名，来自关联查询")
    private String employeeName;

    @Schema(description = "订单总金额")
    private BigDecimal totalAmount;

    @Schema(description = "订单状态")
    private OrderStatus status;

    @Schema(description = "状态说明")
    private String statusLabel;

    @Schema(description = "支付时间")
    private LocalDateTime payTime;

    @Schema(description = "乐观锁版本号")
    private Integer version;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "订单明细")
    private List<OrderItem> items;
}
