package com.example.validation.common.constraint;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Arrays;
import java.util.Objects;

/**
 * {@link EnumValue @EnumValue} 的校验器实现。
 * <p>
 * {@link ConstraintValidator} 有两个泛型：约束注解类型、被校验字段的类型。
 * {@code initialize} 在容器启动时执行一次，用于读取注解属性；
 * {@code isValid} 每次校验执行，返回 {@code false} 即视为不通过。
 * </p>
 * <p>约定：{@code null} 与空串视为通过，是否必填交给 {@code @NotNull}/{@code @NotBlank} 负责，
 * 本校验器只判断"如果传了值，值是否合法"。</p>
 */
public class EnumValueValidator implements ConstraintValidator<EnumValue, Object> {

    private Class<? extends Enum<?>> enumClass;

    @Override
    public void initialize(EnumValue annotation) {
        this.enumClass = annotation.value();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        // null / 空串交由 @NotNull/@NotBlank 处理，这里直接放行
        if (value == null) {
            return true;
        }
        String strValue = value.toString();
        if (strValue.isEmpty()) {
            return true;
        }
        Enum<?>[] constants = enumClass.getEnumConstants();
        if (constants == null) {
            return false;
        }
        // 命中任意一个枚举的合法 code 即通过
        return Arrays.stream(constants)
                .filter(c -> c instanceof BaseEnum)
                .map(c -> ((BaseEnum) c).getCode())
                .anyMatch(code -> Objects.equals(String.valueOf(code), strValue));
    }
}
