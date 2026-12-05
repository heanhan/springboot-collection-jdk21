package com.example.mybatis.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * 文章状态枚举，用于演示枚举字段与数据库状态码互转。
 */
@Getter
public enum ArticleStatus {

    DRAFT(0, "草稿"),
    PUBLISHED(1, "已发布"),
    OFFLINE(2, "已下线");

    @EnumValue
    private final Integer code;

    private final String label;

    ArticleStatus(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    @JsonValue
    public Integer getCode() {
        return code;
    }

    /**
     * 从接口传入的数据库 code 转枚举。
     */
    public static ArticleStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        for (ArticleStatus value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        return null;
    }
}
