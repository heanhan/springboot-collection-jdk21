package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 订单明细创建入参。
 */
@Data
@Schema(description = "订单明细创建参数")
public class OrderItemCreateVo {

    @NotNull(message = "商品 id 不能为空")
    @Schema(description = "商品 id")
    private Long productId;

    @NotNull(message = "购买数量不能为空")
    @Min(value = 1, message = "购买数量必须大于 0")
    @Schema(description = "购买数量")
    private Integer quantity;
}
