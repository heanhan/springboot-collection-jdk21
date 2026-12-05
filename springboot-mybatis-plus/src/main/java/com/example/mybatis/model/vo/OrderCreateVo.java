package com.example.mybatis.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 订单创建入参。
 *
 * <p>这是主从表事务示例：订单头和订单明细一起提交，服务层必须保证“保存订单、保存明细、扣库存”
 * 要么全部成功，要么全部回滚。</p>
 */
@Data
@Schema(description = "订单创建参数")
public class OrderCreateVo {

    @NotNull(message = "下单员工不能为空")
    @Schema(description = "下单员工 id")
    private Long employeeId;

    @Valid
    @NotEmpty(message = "订单明细不能为空")
    @Schema(description = "订单明细")
    private List<OrderItemCreateVo> items;
}
