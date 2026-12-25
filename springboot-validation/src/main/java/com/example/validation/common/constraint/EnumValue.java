package com.example.validation.common.constraint;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.CONSTRUCTOR;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.TYPE_USE;

/**
 * 自定义校验注解 —— 枚举值校验。
 * <p>
 * 用于约束某个字段的取值必须落在指定枚举（实现 {@link BaseEnum}）的合法 code 集合内，
 * 例如性别只允许 0/1/2。校验逻辑由 {@link EnumValueValidator} 实现。
 * </p>
 * <p>
 * 一个"可用的"自定义约束注解必须包含三件套：{@code message}、{@code groups}、{@code payload}，
 * 并通过 {@code @Constraint(validatedBy = ...)} 绑定校验器。
 * </p>
 */
@Documented
@Target({FIELD, METHOD, PARAMETER, ANNOTATION_TYPE, CONSTRUCTOR, TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = EnumValueValidator.class)
public @interface EnumValue {

    /** 默认错误提示，可通过注解的 message 属性覆盖 */
    String message() default "取值不在允许的枚举范围内";

    /** 分组校验，标准三件套之一 */
    Class<?>[] groups() default {};

    /** 负载信息，标准三件套之一 */
    Class<? extends Payload>[] payload() default {};

    /** 目标枚举类，必须实现 {@link BaseEnum} */
    Class<? extends Enum<?>> value();
}
