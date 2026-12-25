package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.dto.AuditQueryRequest;
import com.example.portal.model.vo.PageResult;
import com.example.portal.entity.PortalAuditLog;
import com.example.portal.service.AuditService;
import jakarta.annotation.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    @Resource
    private AuditService auditService;

    @PostMapping("/page")
    public ResultBody<PageResult<PortalAuditLog>> page(@RequestBody AuditQueryRequest request) {
        return ResultBody.success(auditService.page(
                request.getPage(), request.getSize(), request.getModule(), request.getAction()));
    }
}
