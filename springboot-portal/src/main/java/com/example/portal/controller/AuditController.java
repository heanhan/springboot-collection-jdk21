package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.vo.PageResult;
import com.example.portal.entity.PortalAuditLog;
import com.example.portal.service.AuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/page")
    public ResultBody<PageResult<PortalAuditLog>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String action) {
        return ResultBody.success(auditService.page(page, size, module, action));
    }
}
