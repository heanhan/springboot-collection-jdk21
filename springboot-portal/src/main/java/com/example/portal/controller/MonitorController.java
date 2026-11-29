package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.vo.DashboardView;
import com.example.portal.model.vo.ServiceHealth;
import com.example.portal.service.DashboardService;
import com.example.portal.service.MonitorService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/monitor")
@PreAuthorize("hasRole('ADMIN')")
public class MonitorController {

    private final MonitorService monitorService;
    private final DashboardService dashboardService;

    public MonitorController(MonitorService monitorService, DashboardService dashboardService) {
        this.monitorService = monitorService;
        this.dashboardService = dashboardService;
    }

    @GetMapping("/services")
    public ResultBody<List<ServiceHealth>> services() {
        return ResultBody.success(monitorService.services());
    }

    @GetMapping("/metrics")
    public ResultBody<DashboardView> metrics() {
        return ResultBody.success(dashboardService.dashboard());
    }
}
