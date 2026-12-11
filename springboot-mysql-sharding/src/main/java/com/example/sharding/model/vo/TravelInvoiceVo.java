package com.example.sharding.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 发票出参
 */
@Data
public class TravelInvoiceVo {

    /**
     * 发票ID：ShardingSphere SNOWFLAKE 生成，同时是分表键
     */
    private Long id;

    /**
     * 申请用户ID：分库键
     */
    private Long userId;

    /**
     * 关联订单ID
     */
    private Long orderId;

    /**
     * 发票抬头
     */
    private String invoiceTitle;

    /**
     * 纳税人识别号
     */
    private String taxNo;

    /**
     * 开票金额
     */
    private BigDecimal amount;

    /**
     * 开票状态
     */
    private String invoiceStatus;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    /**
     * 本次操作预期的路由节点与 SQL 条数，便于对照日志
     */
    private String routeHint;
}
