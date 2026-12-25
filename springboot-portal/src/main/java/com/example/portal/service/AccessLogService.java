package com.example.portal.service;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 门户访问日志与操作审计服务：拦截器回调写入 portal_access_log / portal_audit_log。
 */
public interface AccessLogService {

    /**
     * 记录一次接口访问，写操作额外生成审计流水。
     *
     * @param request     当前请求
     * @param startMillis 请求进入时间戳
     * @param status      响应状态码
     * @param exception   处理过程中的异常，无异常时为 null
     */
    void record(HttpServletRequest request, long startMillis, int status, Exception exception);
}
