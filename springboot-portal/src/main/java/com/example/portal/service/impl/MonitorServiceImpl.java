package com.example.portal.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.portal.config.PortalProperties;
import com.example.portal.entity.PortalApp;
import com.example.portal.mapper.PortalAppMapper;
import com.example.portal.model.vo.ServiceHealth;
import com.example.portal.service.MonitorService;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Service
public class MonitorServiceImpl implements MonitorService {

    @Resource
    private JdbcTemplate jdbcTemplate;
    @Resource
    private StringRedisTemplate redisTemplate;
    @Resource
    private PortalAppMapper appMapper;
    @Resource
    private PortalProperties properties;

    /** JDK 自带 HTTP 客户端，仅用于探测下游服务健康端点 */
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    @Override
    public List<ServiceHealth> coreHealth() {
        List<ServiceHealth> health = new ArrayList<>();
        health.add(new ServiceHealth("门户服务", "PORTAL", "UP", "Spring Boot 应用运行中", 0));
        health.add(checkDatabase());
        health.add(checkRedis());
        health.add(checkHttp("OAuth 单点中心", "OAUTH",
                properties.getOauthBaseUrl() + "/.well-known/jwks.json", "JWK 公钥可访问"));
        health.add(checkHttp("API 网关", "GATEWAY",
                properties.getGatewayUrl() + "/actuator/health", "网关健康检查通过"));
        return health;
    }

    @Override
    public List<ServiceHealth> services() {
        List<ServiceHealth> health = new ArrayList<>(coreHealth());
        List<PortalApp> apps = appMapper.selectList(new LambdaQueryWrapper<PortalApp>()
                .eq(PortalApp::getStatus, 1)
                .orderByAsc(PortalApp::getSort));
        for (PortalApp app : apps) {
            String base = app.getUrl().endsWith("/")
                    ? app.getUrl().substring(0, app.getUrl().length() - 1)
                    : app.getUrl();
            String path = app.getHealthPath() == null ? "/actuator/health" : app.getHealthPath();
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            health.add(checkHttp(app.getAppName(), "APP", base + path, "应用健康检查通过"));
        }
        return health;
    }

    private ServiceHealth checkDatabase() {
        long start = System.currentTimeMillis();
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return new ServiceHealth("MySQL", "DATABASE", "UP", "数据库连接正常",
                    System.currentTimeMillis() - start);
        } catch (Exception exception) {
            return new ServiceHealth("MySQL", "DATABASE", "DOWN", "数据库连接失败",
                    System.currentTimeMillis() - start);
        }
    }

    private ServiceHealth checkRedis() {
        long start = System.currentTimeMillis();
        try (var connection = redisTemplate.getConnectionFactory().getConnection()) {
            String pong = connection.ping();
            return new ServiceHealth("Redis", "CACHE", "PONG".equalsIgnoreCase(pong) ? "UP" : "DOWN",
                    "Redis 连接正常", System.currentTimeMillis() - start);
        } catch (Exception exception) {
            return new ServiceHealth("Redis", "CACHE", "DOWN", "Redis 连接失败",
                    System.currentTimeMillis() - start);
        }
    }

    private ServiceHealth checkHttp(String name, String type, String url, String successDetail) {
        long start = System.currentTimeMillis();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            boolean up = response.statusCode() >= 200 && response.statusCode() < 300;
            return new ServiceHealth(name, type, up ? "UP" : "DOWN",
                    up ? successDetail : "HTTP " + response.statusCode(),
                    System.currentTimeMillis() - start);
        } catch (Exception exception) {
            return new ServiceHealth(name, type, "DOWN", "服务暂不可达",
                    System.currentTimeMillis() - start);
        }
    }
}
