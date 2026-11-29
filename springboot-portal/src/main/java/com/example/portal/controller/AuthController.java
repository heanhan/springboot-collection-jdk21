package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.dto.CaptchaResponse;
import com.example.portal.dto.LoginRequest;
import com.example.portal.dto.LoginResponse;
import com.example.portal.dto.OAuthUserInfo;
import com.example.portal.dto.TokenResponse;
import com.example.oauth.security.starter.UserContextHolder;
import com.example.portal.service.AuthCookieService;
import com.example.portal.service.OAuthGatewayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final OAuthGatewayService oauthService;
    private final AuthCookieService cookieService;

    public AuthController(OAuthGatewayService oauthService, AuthCookieService cookieService) {
        this.oauthService = oauthService;
        this.cookieService = cookieService;
    }

    @PostMapping("/login")
    public ResultBody<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                           HttpServletResponse response) {
        TokenResponse token = oauthService.login(request);
        response.addCookie(cookieService.create(token.refreshToken(), token.refreshExpiresIn()));
        return ResultBody.success(LoginResponse.from(token));
    }

    @PostMapping("/refresh")
    public ResultBody<LoginResponse> refresh(HttpServletRequest request,
                                             HttpServletResponse response) {
        TokenResponse token = oauthService.refresh(cookieService.read(request));
        response.addCookie(cookieService.create(token.refreshToken(), token.refreshExpiresIn()));
        return ResultBody.success(LoginResponse.from(token));
    }

    @PostMapping("/logout")
    public ResultBody<Void> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            HttpServletRequest request,
            HttpServletResponse response) {
        String refreshToken = null;
        try {
            refreshToken = cookieService.read(request);
            oauthService.logout(authorization, refreshToken);
        } catch (Exception exception) {
            log.warn("退出登录时认证中心调用失败，仍清理本地会话");
        }
        response.addCookie(cookieService.clear());
        return ResultBody.success();
    }

    @GetMapping("/captcha")
    public ResultBody<CaptchaResponse> captcha() {
        return ResultBody.success(oauthService.captcha());
    }

    @GetMapping("/current")
    public ResultBody<OAuthUserInfo> current(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return ResultBody.success(oauthService.currentUser(authorization));
    }

    @GetMapping("/menus")
    public ResultBody<List<Map<String, Object>>> menus() {
        boolean admin = UserContextHolder.getRequired().hasRole("ADMIN");
        List<Map<String, Object>> menus = new ArrayList<>();
        menus.add(menu("工作台", "/dashboard", "LayoutDashboard", List.of("USER", "ADMIN")));
        menus.add(menu("应用中心", "/apps", "AppWindow", List.of("USER", "ADMIN")));
        menus.add(menu("消息中心", "/messages", "Bell", List.of("USER", "ADMIN")));
        menus.add(menu("我的待办", "/todos", "ListTodo", List.of("USER", "ADMIN")));
        menus.add(menu("收藏", "/favorites", "Star", List.of("USER", "ADMIN")));
        menus.add(menu("最近访问", "/recents", "History", List.of("USER", "ADMIN")));
        if (admin) {
            menus.add(menu("应用管理", "/admin/apps", "Settings2", List.of("ADMIN")));
            menus.add(menu("审计日志", "/audit", "ScrollText", List.of("ADMIN")));
            menus.add(menu("监控运维", "/monitor", "Activity", List.of("ADMIN")));
        }
        menus.add(menu("个人中心", "/profile", "UserRound", List.of("USER", "ADMIN")));
        return ResultBody.success(menus);
    }

    private Map<String, Object> menu(String title, String path, String icon, List<String> roles) {
        Map<String, Object> menu = new LinkedHashMap<>();
        menu.put("title", title);
        menu.put("path", path);
        menu.put("icon", icon);
        menu.put("roles", roles);
        return menu;
    }
}
