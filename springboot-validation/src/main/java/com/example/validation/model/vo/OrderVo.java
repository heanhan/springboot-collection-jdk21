package com.example.validation.model.vo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 嵌套（级联）校验示范 —— 订单。
 * <p>
 * 关键点：父对象只写 {@code @Validated}/{@code @Valid} 只会校验自己直接的字段，
 * 想深入校验内部对象（或集合元素）的字段，必须在对应字段上再加 {@code @Valid} 开启级联，
 * 否则 {@link AddressVo}/{@link OrderItemVo} 内部的注解不会生效。
 * </p>
 */
@Data
@Accessors(chain = true)
public class OrderVo {

    /** 订单号：父对象自身字段，直接参与校验 */
    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    /** 收货地址：加 @Valid 才会级联校验 AddressVo 内部字段；对象本身用 @NotNull 判空（@NotEmpty 不支持普通对象） */
    @Valid
    @NotNull(message = "收货地址不能为空")
    private AddressVo address;

    /** 明细列表：@Valid 会级联校验集合中的每一个元素 */
    @Valid
    @NotEmpty(message = "订单明细不能为空")
    private List<OrderItemVo> items;

    /** 优惠券数量：父对象自身字段 */
    @Min(value = 0, message = "优惠券数量不能为负")
    private Integer couponCount;
}
