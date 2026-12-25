package com.example.portal.service.impl;

import com.example.common.enums.CommonEnum;
import com.example.common.exceptins.BizException;
import com.example.portal.config.PortalProperties;
import com.example.portal.service.AuthCookieService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AuthCookieServiceImpl implements AuthCookieService {

    @Resource
    private PortalProperties properties;

    @Override
    public Cookie create(String refreshToken, long maxAge) {
        Cookie cookie = new Cookie(properties.getRefreshCookieName(), refreshToken);
        cookie.setHttpOnly(true);
        cookie.setSecure(properties.isRefreshCookieSecure());
        cookie.setPath(properties.getRefreshCookiePath());
        cookie.setMaxAge((int) Math.min(maxAge, Integer.MAX_VALUE));
        cookie.setAttribute("SameSite", "Lax");
        return cookie;
    }

    @Override
    public Cookie clear() {
        Cookie cookie = new Cookie(properties.getRefreshCookieName(), "");
        cookie.setHttpOnly(true);
        cookie.setSecure(properties.isRefreshCookieSecure());
        cookie.setPath(properties.getRefreshCookiePath());
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Lax");
        return cookie;
    }

    @Override
    public String read(HttpServletRequest request) {
        if (request.getCookies() == null) {
            throw new BizException(CommonEnum.UNAUTHORIZED);
        }
        for (Cookie cookie : request.getCookies()) {
            if (properties.getRefreshCookieName().equals(cookie.getName())
                    && StringUtils.hasText(cookie.getValue())) {
                return cookie.getValue();
            }
        }
        throw new BizException(CommonEnum.UNAUTHORIZED);
    }
}
