package com.example.validation.model.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 嵌套校验示范 —— 收货地址（作为 {@link OrderVo} 的内嵌对象）。
 * <p>本身字段带普通约束，是否被级联校验取决于父对象字段上是否标注 {@code @Valid}。</p>
 */
@Data
@Accessors(chain = true)
public class AddressVo {

    @NotBlank(message = "省份不能为空")
    private String province;

    @NotBlank(message = "城市不能为空")
    private String city;

    @NotBlank(message = "详细地址不能为空")
    @Size(max = 120, message = "详细地址过长")
    private String detail;

    @Pattern(regexp = "^\\d{6}$", message = "邮编需为 6 位数字")
    private String zipCode;
}
