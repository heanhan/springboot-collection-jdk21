package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 库存扣减入参。
 */
@Data
@Schema(description = "库存扣减参数")
public class StockDeductVo {

    @NotNull(message = "商品 id 不能为空")
    @Schema(description = "商品 id")
    private Long productId;

    @NotNull(message = "扣减数量不能为空")
    @Min(value = 1, message = "扣减数量必须大于 0")
    @Schema(description = "扣减数量")
    private Integer quantity;

    @Schema(description = "乐观锁冲突重试次数")
    private Integer retryTimes = 3;
}
