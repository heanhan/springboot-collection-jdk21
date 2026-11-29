package com.example.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.enums.CommonEnum;
import com.example.common.exceptins.BizException;
import com.example.portal.config.PortalProperties;
import com.example.portal.dto.AppSaveRequest;
import com.example.portal.dto.SsoUserResponse;
import com.example.portal.dto.VisitResponse;
import com.example.portal.entity.PortalApp;
import com.example.portal.entity.PortalFavorite;
import com.example.portal.entity.PortalRecent;
import com.example.portal.mapper.PortalAppMapper;
import com.example.portal.mapper.PortalFavoriteMapper;
import com.example.portal.mapper.PortalRecentMapper;
import com.example.portal.model.vo.PageResult;
import com.example.oauth.security.starter.OAuthUser;
import com.example.oauth.security.starter.UserContextHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AppService {

    private final PortalAppMapper appMapper;
    private final PortalFavoriteMapper favoriteMapper;
    private final PortalRecentMapper recentMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PortalProperties properties;

    public AppService(PortalAppMapper appMapper,
                      PortalFavoriteMapper favoriteMapper,
                      PortalRecentMapper recentMapper,
                      StringRedisTemplate redisTemplate,
                      ObjectMapper objectMapper,
                      PortalProperties properties) {
        this.appMapper = appMapper;
        this.favoriteMapper = favoriteMapper;
        this.recentMapper = recentMapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public List<PortalApp> list(String keyword, String category) {
        List<PortalApp> apps = appMapper.selectList(new LambdaQueryWrapper<PortalApp>()
                .eq(PortalApp::getStatus, 1)
                .eq(PortalApp::getVisible, 1)
                .and(StringUtils.hasText(keyword), wrapper -> wrapper
                        .like(PortalApp::getAppName, keyword)
                        .or().like(PortalApp::getDescription, keyword))
                .eq(StringUtils.hasText(category), PortalApp::getCategory, category)
                .orderByAsc(PortalApp::getSort)
                .orderByDesc(PortalApp::getId));
        enrich(apps);
        return apps;
    }

    public PortalApp detail(Long id) {
        PortalApp app = appMapper.selectById(id);
        if (app == null || app.getStatus() != 1 || app.getVisible() != 1) {
            throw new BizException(404, "应用不存在或已停用");
        }
        enrich(List.of(app));
        return app;
    }

    public PageResult<PortalApp> adminPage(long page, long size, String keyword, Integer status) {
        Page<PortalApp> result = appMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<PortalApp>()
                        .eq(status != null, PortalApp::getStatus, status)
                        .and(StringUtils.hasText(keyword), wrapper -> wrapper
                                .like(PortalApp::getAppName, keyword)
                                .or().like(PortalApp::getAppCode, keyword)
                                .or().like(PortalApp::getAppKey, keyword))
                        .orderByAsc(PortalApp::getSort)
                        .orderByDesc(PortalApp::getId));
        return PageResult.from(result);
    }

    @Transactional
    public PortalApp create(AppSaveRequest request) {
        validateUrl(request.url());
        ensureUnique(request.appKey(), request.appCode(), null);
        PortalApp app = new PortalApp();
        apply(app, request);
        app.setStatus(defaultValue(request.status(), 1));
        app.setSort(defaultValue(request.sort(), 0));
        app.setVisible(defaultValue(request.visible(), 1));
        app.setSsoEnabled(defaultValue(request.ssoEnabled(), 1));
        app.setHealthPath(defaultValue(request.healthPath(), "/actuator/health"));
        appMapper.insert(app);
        return app;
    }

    @Transactional
    public PortalApp update(Long id, AppSaveRequest request) {
        PortalApp app = requireApp(id);
        validateUrl(request.url());
        ensureUnique(request.appKey(), request.appCode(), id);
        apply(app, request);
        app.setStatus(defaultValue(request.status(), 1));
        app.setSort(defaultValue(request.sort(), 0));
        app.setVisible(defaultValue(request.visible(), 1));
        app.setSsoEnabled(defaultValue(request.ssoEnabled(), 1));
        app.setHealthPath(defaultValue(request.healthPath(), "/actuator/health"));
        appMapper.updateById(app);
        return app;
    }

    @Transactional
    public void delete(Long id) {
        requireApp(id);
        favoriteMapper.delete(new LambdaQueryWrapper<PortalFavorite>().eq(PortalFavorite::getAppId, id));
        recentMapper.delete(new LambdaQueryWrapper<PortalRecent>().eq(PortalRecent::getAppId, id));
        appMapper.deleteById(id);
    }

    @Transactional
    public PortalApp changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(CommonEnum.PARAM_ERROR);
        }
        PortalApp app = requireApp(id);
        app.setStatus(status);
        appMapper.updateById(app);
        return app;
    }

    @Transactional
    public void favorite(Long id, boolean add) {
        requireApp(id);
        OAuthUser user = UserContextHolder.getRequired();
        PortalFavorite favorite = favoriteMapper.selectOne(new LambdaQueryWrapper<PortalFavorite>()
                .eq(PortalFavorite::getUserId, user.getUserId())
                .eq(PortalFavorite::getAppId, id));
        if (add && favorite == null) {
            favorite = new PortalFavorite();
            favorite.setUserId(user.getUserId());
            favorite.setAppId(id);
            favoriteMapper.insert(favorite);
        } else if (!add && favorite != null) {
            favoriteMapper.deleteById(favorite.getId());
        }
    }

    public List<PortalApp> favorites() {
        OAuthUser user = UserContextHolder.getRequired();
        List<PortalFavorite> favorites = favoriteMapper.selectList(
                new LambdaQueryWrapper<PortalFavorite>()
                        .eq(PortalFavorite::getUserId, user.getUserId())
                        .orderByDesc(PortalFavorite::getCreateTime));
        List<PortalApp> apps = loadApps(favorites.stream().map(PortalFavorite::getAppId).toList());
        apps.forEach(app -> app.setFavorited(true));
        return apps;
    }

    public List<PortalApp> recents() {
        OAuthUser user = UserContextHolder.getRequired();
        List<PortalRecent> recents = recentMapper.selectList(
                new LambdaQueryWrapper<PortalRecent>()
                        .eq(PortalRecent::getUserId, user.getUserId())
                        .orderByDesc(PortalRecent::getLastVisitTime));
        Map<Long, PortalApp> appMap = loadApps(
                        recents.stream().map(PortalRecent::getAppId).toList())
                .stream().collect(Collectors.toMap(PortalApp::getId, Function.identity()));
        return recents.stream()
                .map(recent -> {
                    PortalApp app = appMap.get(recent.getAppId());
                    if (app == null) {
                        return null;
                    }
                    app.setLastVisitTime(recent.getLastVisitTime());
                    app.setVisitCount(recent.getVisitCount());
                    app.setFavorited(isFavorite(user.getUserId(), app.getId()));
                    return app;
                })
                .filter(app -> app != null)
                .toList();
    }

    @Transactional
    public VisitResponse visit(Long id) {
        PortalApp app = requireApp(id);
        if (app.getStatus() != 1 || app.getVisible() != 1) {
            throw new BizException(404, "应用不存在或已停用");
        }
        OAuthUser user = UserContextHolder.getRequired();
        PortalRecent recent = recentMapper.selectOne(new LambdaQueryWrapper<PortalRecent>()
                .eq(PortalRecent::getUserId, user.getUserId())
                .eq(PortalRecent::getAppId, id));
        if (recent == null) {
            recent = new PortalRecent();
            recent.setUserId(user.getUserId());
            recent.setAppId(id);
            recent.setVisitCount(1L);
            recent.setLastVisitTime(java.time.LocalDateTime.now());
            recentMapper.insert(recent);
        } else {
            recent.setVisitCount(defaultValue(recent.getVisitCount(), 0L) + 1);
            recent.setLastVisitTime(java.time.LocalDateTime.now());
            recentMapper.updateById(recent);
        }

        if (app.getSsoEnabled() == null || app.getSsoEnabled() != 1) {
            return new VisitResponse(app.getUrl(), "", 0);
        }

        String ticket = UUID.randomUUID().toString().replace("-", "");
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.ssoTicketSeconds());
        SsoUserResponse ssoUser = new SsoUserResponse(
                user.getUserId(), user.getUsername(), user.getNickname(),
                user.getRoles(), user.getPermissions(), id, now, expiresAt);
        try {
            redisTemplate.opsForValue().set(
                    "portal:sso:ticket:" + ticket,
                    objectMapper.writeValueAsString(ssoUser),
                    Duration.ofSeconds(properties.ssoTicketSeconds()));
        } catch (Exception exception) {
            throw new BizException(503, "单点登录票据生成失败");
        }

        String launchUrl = UriComponentsBuilder.fromUriString(app.getUrl())
                .queryParam("portal_ticket", ticket)
                .build()
                .toUriString();
        return new VisitResponse(launchUrl, ticket, properties.ssoTicketSeconds());
    }

    public SsoUserResponse exchangeTicket(String ticket) {
        if (!StringUtils.hasText(ticket)) {
            throw new BizException(CommonEnum.PARAM_ERROR);
        }
        String value = redisTemplate.opsForValue().getAndDelete("portal:sso:ticket:" + ticket);
        if (!StringUtils.hasText(value)) {
            throw new BizException(401, "单点登录票据无效或已过期");
        }
        try {
            SsoUserResponse user = objectMapper.readValue(value, SsoUserResponse.class);
            if (user.expiresAt().isBefore(Instant.now())) {
                throw new BizException(401, "单点登录票据已过期");
            }
            return user;
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BizException(401, "单点登录票据无效");
        }
    }

    private void enrich(List<PortalApp> apps) {
        if (apps.isEmpty()) {
            return;
        }
        OAuthUser user = UserContextHolder.getRequired();
        Set<Long> favoriteIds = favoriteMapper.selectList(new LambdaQueryWrapper<PortalFavorite>()
                        .eq(PortalFavorite::getUserId, user.getUserId())
                        .in(PortalFavorite::getAppId, apps.stream().map(PortalApp::getId).toList()))
                .stream().map(PortalFavorite::getAppId).collect(Collectors.toSet());
        Map<Long, PortalRecent> recentMap = recentMapper.selectList(new LambdaQueryWrapper<PortalRecent>()
                        .eq(PortalRecent::getUserId, user.getUserId())
                        .in(PortalRecent::getAppId, apps.stream().map(PortalApp::getId).toList()))
                .stream().collect(Collectors.toMap(PortalRecent::getAppId, Function.identity()));
        apps.forEach(app -> {
            app.setFavorited(favoriteIds.contains(app.getId()));
            PortalRecent recent = recentMap.get(app.getId());
            if (recent != null) {
                app.setLastVisitTime(recent.getLastVisitTime());
                app.setVisitCount(recent.getVisitCount());
            }
        });
    }

    private List<PortalApp> loadApps(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return appMapper.selectBatchIds(ids);
    }

    private boolean isFavorite(Long userId, Long appId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<PortalFavorite>()
                .eq(PortalFavorite::getUserId, userId)
                .eq(PortalFavorite::getAppId, appId)) > 0;
    }

    private PortalApp requireApp(Long id) {
        PortalApp app = appMapper.selectById(id);
        if (app == null) {
            throw new BizException(404, "应用不存在");
        }
        return app;
    }

    private void ensureUnique(String appKey, String appCode, Long excludeId) {
        Long keyCount = appMapper.selectCount(new LambdaQueryWrapper<PortalApp>()
                .eq(PortalApp::getAppKey, appKey)
                .ne(excludeId != null, PortalApp::getId, excludeId));
        Long codeCount = appMapper.selectCount(new LambdaQueryWrapper<PortalApp>()
                .eq(PortalApp::getAppCode, appCode)
                .ne(excludeId != null, PortalApp::getId, excludeId));
        if (keyCount > 0 || codeCount > 0) {
            throw new BizException(CommonEnum.INVALID_PARAM_EXIST);
        }
    }

    private void apply(PortalApp app, AppSaveRequest request) {
        app.setAppKey(request.appKey().trim());
        app.setAppCode(request.appCode().trim());
        app.setAppName(request.appName().trim());
        app.setDescription(request.description());
        app.setIcon(defaultValue(request.icon(), "AppWindow"));
        app.setCategory(defaultValue(request.category(), "其他"));
        app.setUrl(request.url().trim());
        app.setOwner(request.owner());
    }

    private void validateUrl(String url) {
        try {
            URI uri = URI.create(url);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                throw new IllegalArgumentException();
            }
        } catch (Exception exception) {
            throw new BizException(CommonEnum.PARAM_ERROR);
        }
    }

    private <T> T defaultValue(T value, T defaultValue) {
        return value == null ? defaultValue : value;
    }
}
