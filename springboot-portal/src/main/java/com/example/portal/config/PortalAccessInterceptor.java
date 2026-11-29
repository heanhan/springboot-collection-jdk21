package com.example.portal.config;

import com.example.common.exceptins.BizException;
import com.example.oauth.security.starter.UserContextHolder;
import com.example.portal.service.AccessLogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class PortalAccessInterceptor implements HandlerInterceptor {

    private static final String START_TIME = "portal.startTime";
    private static final String CURRENT_USER = "portal.currentUser";

    private final AccessLogService accessLogService;

    public PortalAccessInterceptor(AccessLogService accessLogService) {
        this.accessLogService = accessLogService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_TIME, System.currentTimeMillis());
        try {
            request.setAttribute(CURRENT_USER, UserContextHolder.getRequired());
        } catch (BizException ignored) {
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        Object start = request.getAttribute(START_TIME);
        long startMillis = start instanceof Long value ? value : System.currentTimeMillis();
        accessLogService.record(request, startMillis, response.getStatus(), exception);
        request.removeAttribute(CURRENT_USER);
        request.removeAttribute(START_TIME);
    }
}
