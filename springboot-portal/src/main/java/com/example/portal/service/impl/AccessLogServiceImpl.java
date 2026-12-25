package com.example.portal.service.impl;

import com.example.common.exceptins.BizException;
import com.example.portal.entity.PortalAccessLog;
import com.example.portal.entity.PortalAuditLog;
import com.example.portal.mapper.PortalAccessLogMapper;
import com.example.portal.mapper.PortalAuditLogMapper;
import com.example.portal.service.AccessLogService;
import com.example.oauth.security.starter.UserContextHolder;
import com.example.oauth.security.starter.OAuthUser;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
public class AccessLogServiceImpl implements AccessLogService {

    @Resource
    private PortalAccessLogMapper accessLogMapper;
    @Resource
    private PortalAuditLogMapper auditLogMapper;

    @Override
    public void record(HttpServletRequest request, long startMillis, int status, Exception exception) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (StringUtils.hasText(contextPath) && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        if (!uri.startsWith("/api/") || uri.startsWith("/api/auth/")
                || uri.startsWith("/api/sso/") || uri.startsWith("/api/dashboard")
                || uri.startsWith("/api/monitor")) {
            return;
        }
        try {
            OAuthUser user = currentUser();
            long duration = Math.max(0, System.currentTimeMillis() - startMillis);
            String traceId = request.getHeader("X-Request-Id");
            if (!StringUtils.hasText(traceId)) {
                traceId = UUID.randomUUID().toString().replace("-", "");
            }
            String method = request.getMethod();
            String ip = request.getRemoteAddr();
            String userAgent = truncate(request.getHeader("User-Agent"), 500);
            Long appId = request.getAttribute("portal.appId") instanceof Long value ? value : null;

            PortalAccessLog accessLog = new PortalAccessLog();
            accessLog.setTraceId(traceId);
            accessLog.setUserId(user == null ? null : user.getUserId());
            accessLog.setUsername(user == null ? null : user.getUsername());
            accessLog.setAppId(appId);
            accessLog.setMethod(method);
            accessLog.setUri(truncate(uri, 500));
            accessLog.setIp(ip);
            accessLog.setUserAgent(userAgent);
            accessLog.setStatus(status);
            accessLog.setDurationMs(duration);
            accessLog.setErrorMsg(exception == null ? null : truncate(exception.getMessage(), 500));
            accessLog.setCreateTime(LocalDateTime.now());
            accessLog.setUpdateTime(LocalDateTime.now());
            accessLogMapper.insert(accessLog);

            // 接口只用 GET/POST，写操作统一为 POST，因此按路径而非请求方法判定审计动作
            String action = action(uri);
            if (action != null && "POST".equalsIgnoreCase(method)) {
                PortalAuditLog auditLog = new PortalAuditLog();
                auditLog.setTraceId(traceId);
                auditLog.setUserId(user == null ? null : user.getUserId());
                auditLog.setUsername(user == null ? null : user.getUsername());
                auditLog.setModule(module(uri));
                auditLog.setAction(action);
                auditLog.setDescription(method + " " + uri);
                auditLog.setMethod(method);
                auditLog.setUri(truncate(uri, 500));
                auditLog.setStatus(status);
                auditLog.setDurationMs(duration);
                auditLog.setIp(ip);
                auditLog.setCreateTime(LocalDateTime.now());
                auditLog.setUpdateTime(LocalDateTime.now());
                auditLogMapper.insert(auditLog);
            }
        } catch (Exception logException) {
            log.warn("记录门户访问日志失败", logException);
        }
    }

    private OAuthUser currentUser() {
        try {
            return UserContextHolder.getRequired();
        } catch (BizException exception) {
            return null;
        }
    }

    private String module(String uri) {
        if (uri.contains("/apps")) {
            return "应用管理";
        }
        if (uri.contains("/announcements")) {
            return "消息公告";
        }
        if (uri.contains("/todos")) {
            return "我的待办";
        }
        if (uri.contains("/favorites")) {
            return "应用收藏";
        }
        return "门户服务";
    }

    /**
     * 依据路径语义判定审计动作；返回 null 表示该请求只是查询，不进入审计流水。
     */
    private String action(String uri) {
        if (uri.endsWith("/list") || uri.endsWith("/page")) {
            return null;
        }
        if (uri.endsWith("/delete")) {
            return "删除";
        }
        if (uri.endsWith("/unfavorite") || uri.endsWith("/favorite") || uri.endsWith("/update")
                || uri.endsWith("/status") || uri.endsWith("/complete") || uri.endsWith("/read")) {
            return "更新";
        }
        if (uri.endsWith("/visit")) {
            return "访问";
        }
        return "新增";
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
