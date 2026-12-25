package com.example.validation.common.constraint;

/**
 * 枚举 code 抽象接口。
 * <p>
 * 任何希望被 {@link EnumValue @EnumValue} 校验的枚举，都实现本接口并提供 {@link #getCode()}，
 * 这样自定义校验器即可通过统一入口拿到枚举的合法取值集合，无需为每个枚举单独写校验逻辑。
 * </p>
 */
public interface BaseEnum {

    /**
     * 枚举对外暴露的编码值（如性别 0/1/2），前端传参即与该值比对。
     *
     * @return 编码值
     */
    Object getCode();
}
