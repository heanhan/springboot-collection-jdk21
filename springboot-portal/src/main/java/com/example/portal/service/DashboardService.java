package com.example.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.portal.entity.PortalApp;
import com.example.portal.mapper.PortalAppMapper;
import com.example.portal.model.vo.DashboardView;
import com.example.portal.model.vo.ServiceHealth;
import com.example.portal.model.vo.TopApp;
import com.example.portal.model.vo.TrendPoint;
import com.example.oauth.security.starter.UserContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final JdbcTemplate jdbcTemplate;
    private final PortalAppMapper appMapper;
    private final AnnouncementService announcementService;
    private final TodoService todoService;
    private final MonitorService monitorService;

    public DashboardService(JdbcTemplate jdbcTemplate,
                            PortalAppMapper appMapper,
                            AnnouncementService announcementService,
                            TodoService todoService,
                            MonitorService monitorService) {
        this.jdbcTemplate = jdbcTemplate;
        this.appMapper = appMapper;
        this.announcementService = announcementService;
        this.todoService = todoService;
        this.monitorService = monitorService;
    }

    public DashboardView dashboard() {
        Long userId = UserContextHolder.getRequired().getUserId();
        long todayPv = number("SELECT COUNT(*) FROM portal_access_log WHERE create_time >= CURDATE()");
        long todayUv = number("SELECT COUNT(DISTINCT user_id) FROM portal_access_log "
                + "WHERE create_time >= CURDATE() AND user_id IS NOT NULL");
        long totalVisits = number("SELECT COUNT(*) FROM portal_access_log WHERE app_id IS NOT NULL");
        long onlineUsers = number("SELECT COUNT(DISTINCT user_id) FROM portal_access_log "
                + "WHERE create_time >= NOW() - INTERVAL 15 MINUTE AND user_id IS NOT NULL");
        long minuteRequests = number("SELECT COUNT(*) FROM portal_access_log "
                + "WHERE create_time >= NOW() - INTERVAL 1 MINUTE");
        long todayErrors = number("SELECT COUNT(*) FROM portal_access_log "
                + "WHERE create_time >= CURDATE() AND status >= 400");
        double errorRate = todayPv == 0 ? 0D
                : Math.round((todayErrors * 10000D / todayPv)) / 100D;
        double avgLatency = decimal("SELECT AVG(duration_ms) FROM portal_access_log "
                + "WHERE create_time >= CURDATE()");
        double qps = Math.round((minuteRequests / 60D) * 100D) / 100D;
        long appCount = appMapper.selectCount(new LambdaQueryWrapper<PortalApp>()
                .eq(PortalApp::getStatus, 1)
                .eq(PortalApp::getVisible, 1));
        List<ServiceHealth> health = monitorService.coreHealth();
        long healthCount = health.stream().filter(item -> "UP".equals(item.status())).count();

        return new DashboardView(
                appCount,
                todayPv,
                todayUv,
                totalVisits,
                announcementService.unreadCount(userId),
                todoService.pendingCount(),
                healthCount,
                onlineUsers,
                Math.round(qps),
                errorRate,
                avgLatency,
                trend(),
                topApps(),
                health
        );
    }

    public List<TrendPoint> trend() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT DATE(create_time) AS day, COUNT(*) AS pv, COUNT(DISTINCT user_id) AS uv "
                        + "FROM portal_access_log WHERE create_time >= CURDATE() - INTERVAL 6 DAY "
                        + "GROUP BY DATE(create_time)");
        Map<LocalDate, TrendPoint> pointMap = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            LocalDate day = ((java.sql.Date) row.get("day")).toLocalDate();
            pointMap.put(day, new TrendPoint(day.toString(), longValue(row.get("pv")), longValue(row.get("uv"))));
        }
        List<TrendPoint> result = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int offset = 6; offset >= 0; offset--) {
            LocalDate day = today.minusDays(offset);
            result.add(pointMap.getOrDefault(day, new TrendPoint(day.toString(), 0, 0)));
        }
        return result;
    }

    public List<TopApp> topApps() {
        return jdbcTemplate.query(
                "SELECT a.id AS app_id, a.app_name, COUNT(l.id) AS visits "
                        + "FROM portal_access_log l JOIN portal_app a ON a.id = l.app_id "
                        + "WHERE l.create_time >= CURDATE() - INTERVAL 6 DAY "
                        + "GROUP BY a.id, a.app_name ORDER BY visits DESC LIMIT 5",
                (rs, rowNum) -> new TopApp(
                        rs.getLong("app_id"), rs.getString("app_name"), rs.getLong("visits")));
    }

    private long number(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    private double decimal(String sql) {
        BigDecimal value = jdbcTemplate.queryForObject(sql, BigDecimal.class);
        return value == null ? 0D : Math.round(value.doubleValue() * 100D) / 100D;
    }

    private long longValue(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
