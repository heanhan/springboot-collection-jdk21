package com.example.validation.common.enums;

import com.example.validation.common.constraint.BaseEnum;

/**
 * 性别枚举，演示 {@code @EnumValue} 自定义校验。
 * <p>实现 {@link BaseEnum} 后即可被 {@code @EnumValue(GenderEnum.class)} 直接复用校验，
 * 校验器通过 {@link #getCode()} 拿到合法 code 集合进行比对。</p>
 */
public enum GenderEnum implements BaseEnum {

    /** 未知 */
    UNKNOWN(0, "未知"),
    /** 男 */
    MALE(1, "男"),
    /** 女 */
    FEMALE(2, "女");

    private final Integer code;
    private final String desc;

    GenderEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 协变返回 {@link Integer}，同时实现 {@link BaseEnum#getCode()}（返回 {@link Object}）。
     * 供 {@code @EnumValue} 校验器统一读取合法 code。
     */
    @Override
    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}
