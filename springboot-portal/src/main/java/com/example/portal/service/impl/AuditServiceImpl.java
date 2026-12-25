package com.example.portal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.portal.entity.PortalAuditLog;
import com.example.portal.mapper.PortalAuditLogMapper;
import com.example.portal.model.vo.PageResult;
import com.example.portal.service.AuditService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AuditServiceImpl implements AuditService {

    @Resource
    private PortalAuditLogMapper auditLogMapper;

    @Override
    public PageResult<PortalAuditLog> page(long page, long size, String module, String action) {
        Page<PortalAuditLog> result = auditLogMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<PortalAuditLog>()
                        .like(StringUtils.hasText(module), PortalAuditLog::getModule, module)
                        .like(StringUtils.hasText(action), PortalAuditLog::getAction, action)
                        .orderByDesc(PortalAuditLog::getCreateTime));
        return PageResult.from(result);
    }
}
