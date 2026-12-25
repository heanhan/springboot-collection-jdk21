package com.example.validation.model.vo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 嵌套校验示范 —— 订单明细项（作为 {@link OrderVo} 集合元素）。
 * <p>父对象在 {@code List} 字段上加 {@code @Valid} 后，集合每个元素都会被级联校验。</p>
 */
@Data
@Accessors(chain = true)
public class OrderItemVo {

    @NotBlank(message = "商品名称不能为空")
    private String productName;

    @NotNull(message = "商品数量不能为空")
    @Min(value = 1, message = "商品数量至少为 1")
    private Integer count;

    @NotNull(message = "商品单价不能为空")
    @Min(value = 0, message = "商品单价不能为负")
    private Integer price;
}
