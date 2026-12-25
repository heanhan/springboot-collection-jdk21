package com.example.portal.service;

import com.example.portal.entity.PortalAuditLog;
import com.example.portal.model.vo.PageResult;

/**
 * 操作审计日志查询服务。
 */
public interface AuditService {

    PageResult<PortalAuditLog> page(long page, long size, String module, String action);
}
