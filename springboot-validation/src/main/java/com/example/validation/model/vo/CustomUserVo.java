package com.example.validation.model.vo;

import com.example.validation.common.enums.GenderEnum;
import com.example.validation.common.constraint.Chinese;
import com.example.validation.common.constraint.EnumValue;
import com.example.validation.common.constraint.PhoneNumber;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 自定义校验注解示范对象。
 * <p>演示三类常见自定义约束的组合使用：枚举值、中文、手机号，均由 common/constraint 下的注解实现。</p>
 */
@Data
@Accessors(chain = true)
public class CustomUserVo {

    /** 姓名必须为中文，且必填 */
    @NotBlank(message = "姓名不能为空")
    @Chinese(message = "姓名只能为中文")
    private String name;

    /** 手机号使用自定义 @PhoneNumber（相比 @Pattern 更语义化） */
    @NotBlank(message = "手机号不能为空")
    @PhoneNumber
    private String phone;

    /** 性别必须是 GenderEnum 中定义的 code（0/1/2） */
    @EnumValue(value = GenderEnum.class, message = "性别取值只能是 0-未知、1-男、2-女")
    private Integer gender;

    /** 自定义注解同样可与内置注解叠加，null 时自定义注解默认放行，必填交给 @NotNull */
    @EnumValue(value = GenderEnum.class)
    private Integer preferredGender;
}
