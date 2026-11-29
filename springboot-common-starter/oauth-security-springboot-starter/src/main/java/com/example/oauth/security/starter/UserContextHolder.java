package com.example.oauth.security.starter;

import com.example.common.enums.CommonEnum;
import com.example.common.exceptins.BizException;

/**
 * 当前登录用户上下文（ThreadLocal）。
 * 由 UserContextFilter 在请求进入时写入、请求结束时清理，
 * 业务代码在任意层通过 get()/getRequired() 获取当前用户，无需传递参数。
 */
public final class UserContextHolder {

    private static final ThreadLocal<OAuthUser> CONTEXT = new ThreadLocal<>();

    private UserContextHolder() {
    }

    /**
     * 获取当前用户，未登录（白名单接口）返回 null。
     */
    public static OAuthUser get() {
        return CONTEXT.get();
    }

    /**
     * 获取当前用户，未登录抛业务异常（UNAUTHORIZED）。
     */
    public static OAuthUser getRequired() {
        OAuthUser user = CONTEXT.get();
        if (user == null) {
            throw new BizException(CommonEnum.UNAUTHORIZED);
        }
        return user;
    }

    /**
     * 写入当前用户（仅供框架过滤器调用）。
     */
    public static void set(OAuthUser user) {
        CONTEXT.set(user);
    }

    /**
     * 清理上下文（仅供框架过滤器调用，防止线程复用串号）。
     */
    public static void clear() {
        CONTEXT.remove();
    }
}