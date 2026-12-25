package com.example.portal.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 首页仪表盘聚合视图。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardView {

    private long appCount;

    private long todayPv;

    private long todayUv;

    private long totalVisits;

    private long pendingAnnouncements;

    private long pendingTodos;

    private long healthCount;

    private long onlineUsers;

    private long qps;

    private double errorRate;

    private double avgLatency;

    private List<TrendPoint> trend;

    private List<TopApp> topApps;

    private List<ServiceHealth> health;
}
