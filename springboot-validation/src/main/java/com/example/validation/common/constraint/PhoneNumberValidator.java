package com.example.validation.common.constraint;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * {@link PhoneNumber @PhoneNumber} 的校验器实现。
 * <p>
 * 手机号正则：以 1 开头，第二位为 3-9，后面跟 9 位数字，共 11 位。
 * 说明：这是一个教学用简化规则，生产环境如需精确到号段应维护更完整的号段表。
 * </p>
 */
public class PhoneNumberValidator implements ConstraintValidator<PhoneNumber, CharSequence> {

    /** 中国大陆手机号：1[3-9] 开头 + 9 位数字 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    private boolean allowBlank;

    @Override
    public void initialize(PhoneNumber annotation) {
        this.allowBlank = annotation.allowBlank();
    }

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null || value.length() == 0) {
            return allowBlank;
        }
        return PHONE_PATTERN.matcher(value).matches();
    }
}
