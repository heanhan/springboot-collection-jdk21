package com.example.oauth.security.starter;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Controller 方法参数注入当前登录用户。
 * 用法：public ResultBody xxx(@CurrentUser OAuthUser user)
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUser {

    /**
     * 是否必须登录：true（默认）未登录抛 UNAUTHORIZED；false 未登录注入 null（用于白名单接口可选取用户）。
     */
    boolean required() default true;
}