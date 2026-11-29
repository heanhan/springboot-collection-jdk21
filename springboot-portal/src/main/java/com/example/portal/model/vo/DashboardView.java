package com.example.portal.model.vo;

import java.util.List;

public record DashboardView(
        long appCount,
        long todayPv,
        long todayUv,
        long totalVisits,
        long pendingAnnouncements,
        long pendingTodos,
        long healthCount,
        long onlineUsers,
        long qps,
        double errorRate,
        double avgLatency,
        List<TrendPoint> trend,
        List<TopApp> topApps,
        List<ServiceHealth> health
) {
}
