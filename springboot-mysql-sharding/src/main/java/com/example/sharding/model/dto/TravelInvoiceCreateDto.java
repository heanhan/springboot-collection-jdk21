package com.example.sharding.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 创建发票入参
 *
 * <p>{@code userId} 是分库键，同时是分片审计放行的依据：发票表（t_travel_invoice）配置了
 * DML_SHARDING_CONDITIONS 审计器，任何缺少分片键条件的 SQL 都会被拒绝，因此这里把它设为必填。
 */
@Data
public class TravelInvoiceCreateDto {

    /**
     * 申请用户ID：分库键，必填
     */
    @NotNull(message = "用户 ID 不能为空（分库键）")
    private Long userId;

    /**
     * 关联订单ID
     */
    @NotNull(message = "订单 ID 不能为空")
    private Long orderId;

    /**
     * 发票抬头
     */
    @NotBlank(message = "发票抬头不能为空")
    private String invoiceTitle;

    /**
     * 纳税人识别号
     */
    private String taxNo;

    /**
     * 开票金额
     */
    @DecimalMin(value = "0.01", message = "开票金额必须大于 0")
    private BigDecimal amount;

    /**
     * 开票状态，缺省为 APPLYING，取值见 {@link com.example.sharding.enums.InvoiceStatus}
     */
    private String invoiceStatus;
}
