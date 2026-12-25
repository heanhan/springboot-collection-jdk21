package com.example.portal.service;

import com.example.portal.model.vo.DashboardView;
import com.example.portal.model.vo.TopApp;
import com.example.portal.model.vo.TrendPoint;

import java.util.List;

/**
 * 首页仪表盘聚合服务：基于 JdbcTemplate 直接做统计 SQL。
 */
public interface DashboardService {

    DashboardView dashboard();

    List<TrendPoint> trend();

    List<TopApp> topApps();
}
