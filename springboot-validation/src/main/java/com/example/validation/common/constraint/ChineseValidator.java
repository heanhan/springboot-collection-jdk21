package com.example.validation.common.constraint;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

/**
 * {@link Chinese @Chinese} 的校验器实现。
 * <p>用正则判断字符串是否全部为中文汉字（含常用中文标点），范围 {@code \u4e00-\u9fa5}。</p>
 */
public class ChineseValidator implements ConstraintValidator<Chinese, CharSequence> {

    /** 中文字符正则：整个字符串只允许汉字与常见中文标点 */
    private static final Pattern CHINESE_PATTERN =
            Pattern.compile("^[\\u4e00-\\u9fa5\\p{Punct}·，。、；：？！“”‘’（）《》【】\\s]+$");

    private boolean allowBlank;

    @Override
    public void initialize(Chinese annotation) {
        this.allowBlank = annotation.allowBlank();
    }

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null || value.length() == 0) {
            // 允许为空则放行，必填交给 @NotBlank
            return allowBlank;
        }
        return CHINESE_PATTERN.matcher(value).matches();
    }
}
