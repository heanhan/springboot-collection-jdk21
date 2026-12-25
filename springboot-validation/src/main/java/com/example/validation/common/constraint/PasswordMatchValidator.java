package com.example.validation.common.constraint;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * {@link PasswordMatch @PasswordMatch} 的校验器实现。
 * <p>
 * 泛型的第二个参数为 {@link Object}，因为约束作用在类上，isValid 收到的是整个被校验对象。
 * 通过反射读取两个字段并比较：不相等时把错误挂到"确认密码"字段上，方便前端定位。
 * </p>
 */
public class PasswordMatchValidator implements ConstraintValidator<PasswordMatch, Object> {

    private String passwordField;
    private String matchingField;

    @Override
    public void initialize(PasswordMatch annotation) {
        this.passwordField = annotation.passwordField();
        this.matchingField = annotation.matchingField();
    }

    @Override
    public boolean isValid(Object target, ConstraintValidatorContext context) {
        if (target == null) {
            return true;
        }
        try {
            Object password = readField(target, passwordField);
            Object matching = readField(target, matchingField);
            boolean matched = Objects.equals(password, matching);
            if (!matched) {
                // 关闭默认提示，改为定位到确认密码字段，返回体里 field 会更精确
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate(
                                "两次输入的密码不一致")
                        .addPropertyNode(matchingField)
                        .addConstraintViolation();
            }
            return matched;
        } catch (ReflectiveOperationException e) {
            // 字段不存在等配置错误，视为校验框架使用有误，直接放行避免误报（也可选择抛异常）
            return true;
        }
    }

    private Object readField(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }
}
