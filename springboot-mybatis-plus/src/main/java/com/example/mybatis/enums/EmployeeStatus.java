package com.example.mybatis.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * 员工状态枚举。
 *
 * <p>MyBatis-Plus 推荐使用 {@link EnumValue} 指定入库字段，也可以用 {@code IEnum} 接口。
 * 本示例用 {@link EnumValue}，因为配置更直观，学习成本低。</p>
 *
 * <p>注意：</p>
 * <ul>
 *     <li>数据库字段类型建议 {@code tinyint/int}，对应 {@code code}。</li>
 *     <li>{@code @JsonValue} 只影响 JSON 输出；如果不加，Jackson 默认输出枚举名称 {@code ON_JOB}。</li>
 *     <li>枚举一旦上线，不要随意修改已有 code 的业务含义。</li>
 * </ul>
 */
@Getter
public enum EmployeeStatus {

    /**
     * 待入职。
     */
    PROBATION(0, "待入职"),

    /**
     * 在职。
     */
    ON_JOB(1, "在职"),

    /**
     * 离职。
     */
    LEAVED(2, "离职");

    @EnumValue
    private final Integer code;

    private final String label;

    EmployeeStatus(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    @JsonValue
    public Integer getCode() {
        return code;
    }

    /**
     * 从数据库 int 值转枚举。
     */
    public static EmployeeStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        for (EmployeeStatus value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
