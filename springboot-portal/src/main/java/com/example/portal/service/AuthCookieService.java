package com.example.portal.service;

import com.example.common.enums.CommonEnum;
import com.example.common.exceptins.BizException;
import com.example.portal.config.PortalProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AuthCookieService {

    private final PortalProperties properties;

    public AuthCookieService(PortalProperties properties) {
        this.properties = properties;
    }

    public Cookie create(String refreshToken, long maxAge) {
        Cookie cookie = new Cookie(properties.refreshCookieName(), refreshToken);
        cookie.setHttpOnly(true);
        cookie.setSecure(properties.refreshCookieSecure());
        cookie.setPath(properties.refreshCookiePath());
        cookie.setMaxAge((int) Math.min(maxAge, Integer.MAX_VALUE));
        cookie.setAttribute("SameSite", "Lax");
        return cookie;
    }

    public Cookie clear() {
        Cookie cookie = new Cookie(properties.refreshCookieName(), "");
        cookie.setHttpOnly(true);
        cookie.setSecure(properties.refreshCookieSecure());
        cookie.setPath(properties.refreshCookiePath());
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Lax");
        return cookie;
    }

    public String read(HttpServletRequest request) {
        if (request.getCookies() == null) {
            throw new BizException(CommonEnum.UNAUTHORIZED);
        }
        for (Cookie cookie : request.getCookies()) {
            if (properties.refreshCookieName().equals(cookie.getName())
                    && StringUtils.hasText(cookie.getValue())) {
                return cookie.getValue();
            }
        }
        throw new BizException(CommonEnum.UNAUTHORIZED);
    }
}
