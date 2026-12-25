package com.example.portal.service;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * refresh token 的 HttpOnly Cookie 读写服务。
 */
public interface AuthCookieService {

    Cookie create(String refreshToken, long maxAge);

    Cookie clear();

    String read(HttpServletRequest request);
}
