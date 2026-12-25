package com.example.validation.common.constraint;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.ElementType.ANNOTATION_TYPE;

/**
 * 自定义校验注解 —— 类级跨字段校验（两次密码一致）。
 * <p>
 * 与字段级约束不同，本注解的 {@code @Target} 是 {@link ElementType#TYPE}（作用在类上），
 * 校验器拿到的是整个对象，从而可以对多个字段做联合判断（如"确认密码 == 密码"）。
 * 这是跨字段/条件校验的标准做法。
 * </p>
 */
@Documented
@Target({TYPE, ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordMatchValidator.class)
public @interface PasswordMatch {

    String message() default "两次输入的密码不一致";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** 主密码字段名 */
    String passwordField() default "password";

    /** 确认密码字段名 */
    String matchingField() default "confirmPassword";

    /**
     * 支持"多组字段"校验：可在同一个类上重复标注本注解，例如同时校验密码和邮箱确认。
     */
    @Documented
    @Target({TYPE, ANNOTATION_TYPE})
    @Retention(RetentionPolicy.RUNTIME)
    @interface List {
        PasswordMatch[] value();
    }
}
