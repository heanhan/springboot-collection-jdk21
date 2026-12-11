package com.example.sharding.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细入参
 */
@Data
public class TravelOrderItemDto {

    /**
     * 出行人姓名
     */
    @NotBlank(message = "出行人姓名不能为空")
    private String travelerName;

    /**
     * 出行人证件号（教学字段，非真实证件格式校验）
     */
    @NotBlank(message = "出行人证件号不能为空")
    private String travelerIdCard;

    /**
     * 单人价格：订单总额为空时由 Service 累加本列表得到
     */
    @DecimalMin(value = "0.00", message = "出行人价格不能为负数")
    private BigDecimal price;
}
