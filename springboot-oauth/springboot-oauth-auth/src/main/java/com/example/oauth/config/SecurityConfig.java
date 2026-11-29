package com.example.oauth.config;

import com.example.oauth.security.*;
import com.example.oauth.service.LoginAttemptService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import java.io.IOException;

/**
 * Spring Security 核心配置（Spring Security 6 / Boot 3.5.16）
 * <p>
 * 双过滤链：
 * 1. Chain 1（order 1）：SSO 授权码链路（/oauth/authorize、/sso/**、SSO 静态页），
 *    基于浏览器 Session + formLogin，未登录访问 authorize 时引导到 /sso-login.html，
 *    登录成功后按 SavedRequest 跳回原 authorize 请求；开启 CSRF 防护（XSRF-TOKEN Cookie + X-XSRF-TOKEN 头），
 *    防止第三方站点诱导用户登录或静默批准授权；
 * 2. Chain 2（order 2，默认）：其余全部路径，沿用 STATELESS JWT 双 Token 链路
 *    （白名单 + JWT 认证过滤器 + 动态 URL 鉴权过滤器），无 Cookie 会话，不需要 CSRF。
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = false, securedEnabled = true, jsr250Enabled = true)
public class SecurityConfig {

    private final UserDetailsService userDetailsService;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final JwtAccessDeniedHandler jwtAccessDeniedHandler;
    private final LoginSuccessHandler loginSuccessHandler;
    private final LoginFailureHandler loginFailureHandler;
    private final LogoutSuccessHandlerImpl logoutSuccessHandler;
    private final JwtProperties jwtProperties;
    private final SecurityProperties securityProperties;
    private final TokenServiceBeanHolder tokenServiceBeanHolder;
    private final DynamicPermissionCache dynamicPermissionCache;
    private final LoginAttemptService loginAttemptService;

    /**
     * 内部辅助类，用于延迟注入 TokenService（避免循环依赖）
     */
    @org.springframework.stereotype.Component
    public static class TokenServiceBeanHolder {
        private final com.example.oauth.service.TokenService tokenService;

        public TokenServiceBeanHolder(com.example.oauth.service.TokenService tokenService) {
            this.tokenService = tokenService;
        }

        public com.example.oauth.service.TokenService getTokenService() {
            return tokenService;
        }
    }

    public SecurityConfig(UserDetailsService userDetailsService,
                          JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
                          JwtAccessDeniedHandler jwtAccessDeniedHandler,
                          LoginSuccessHandler loginSuccessHandler,
                          LoginFailureHandler loginFailureHandler,
                          LogoutSuccessHandlerImpl logoutSuccessHandler,
                          JwtProperties jwtProperties,
                          SecurityProperties securityProperties,
                          TokenServiceBeanHolder tokenServiceBeanHolder,
                          DynamicPermissionCache dynamicPermissionCache,
                          LoginAttemptService loginAttemptService) {
        this.userDetailsService = userDetailsService;
        this.jwtAuthenticationEntryPoint = jwtAuthenticationEntryPoint;
        this.jwtAccessDeniedHandler = jwtAccessDeniedHandler;
        this.loginSuccessHandler = loginSuccessHandler;
        this.loginFailureHandler = loginFailureHandler;
        this.logoutSuccessHandler = logoutSuccessHandler;
        this.jwtProperties = jwtProperties;
        this.securityProperties = securityProperties;
        this.tokenServiceBeanHolder = tokenServiceBeanHolder;
        this.dynamicPermissionCache = dynamicPermissionCache;
        this.loginAttemptService = loginAttemptService;
    }

    // ==================== 密码编码器 ====================

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ==================== AuthenticationManager ====================

    /**
     * 暴露 AuthenticationManager 为 Bean，供 AuthController 登录认证使用
     */
    @Bean
    public AuthenticationManager authenticationManager() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return new ProviderManager(provider);
    }

    // ==================== Chain 1：SSO 授权码链路（Session + formLogin） ====================

    @Bean
    @Order(1)
    public SecurityFilterChain ssoFilterChain(HttpSecurity http) throws Exception {
        http
                // 仅接管授权码端点与 SSO 相关路径
                .securityMatcher("/oauth/authorize", "/oauth/authorize/**", "/sso/**",
                        "/sso-login.html", "/sso-consent.html")
                // 开启 CSRF 防护：令牌写入 XSRF-TOKEN Cookie（非 HttpOnly，静态页 JS 可读），
                // 页面以 X-XSRF-TOKEN 请求头或 _csrf 参数带回；覆盖登录、登出与同意授权三类 POST
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .cors(Customizer.withDefaults())
                // 浏览器会话：已登录用户复用 Session（单点登录核心）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/sso-login.html", "/sso-consent.html", "/sso/login", "/sso/logout").permitAll()
                        .anyRequest().authenticated())
                // 表单登录：登录页为静态页，处理 URL /sso/login；
                // 未登录访问 /oauth/authorize 时由 formLogin 默认入口重定向到登录页，
                // 登录成功后 SavedRequestAwareAuthenticationSuccessHandler 跳回原 authorize 请求
                .formLogin(form -> form
                        .loginPage("/sso-login.html")
                        .loginProcessingUrl("/sso/login")
                        .successHandler(ssoLoginSuccessHandler())
                        .failureHandler((request, response, exception) -> {
                            // 记录失败次数（复用账号锁定机制），并跳回登录页提示错误
                            String username = request.getParameter("username");
                            if (username != null && !username.isEmpty()) {
                                loginAttemptService.recordFailedAttempt(username);
                            }
                            response.sendRedirect("/sso-login.html?error");
                        }))
                // SSO 登出：销毁会话并跳回登录页
                .logout(logout -> logout
                        .logoutUrl("/sso/logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.sendRedirect("/sso-login.html?logout")))
                // 首次访问即生成 CSRF 令牌并写入 Cookie（Security 6 默认延迟到首次使用才生成）
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class);
        return http.build();
    }

    /**
     * SSO 登录成功处理器：重置失败计数后按 SavedRequest 跳回原请求
     */
    private SavedRequestAwareAuthenticationSuccessHandler ssoLoginSuccessHandler() {
        SavedRequestAwareAuthenticationSuccessHandler handler = new SavedRequestAwareAuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                                Authentication authentication) throws ServletException, IOException {
                if (authentication.getPrincipal() instanceof SecurityUser) {
                    loginAttemptService.resetAttempts(((SecurityUser) authentication.getPrincipal()).getUsername());
                }
                super.onAuthenticationSuccess(request, response, authentication);
            }
        };
        // 无 SavedRequest 时（直接访问登录页登录）默认跳转地址
        handler.setDefaultTargetUrl("/sso-login.html");
        return handler;
    }

    /**
     * 触发 CSRF 令牌生成：Spring Security 6 默认延迟到令牌首次被使用时才生成，
     * 这里在请求进入时主动读取一次，确保响应携带 XSRF-TOKEN Cookie 供静态页使用
     */
    private static class CsrfCookieFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                        FilterChain filterChain) throws ServletException, IOException {
            CsrfToken csrfToken = (CsrfToken) request.getAttribute("_csrf");
            if (csrfToken != null) {
                csrfToken.getToken();
            }
            filterChain.doFilter(request, response);
        }
    }

    // ==================== Chain 2：默认 STATELESS JWT 链路 ====================

    @Bean
    @Order(2)
    public SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        http
                // 禁用 CSRF（前后端分离不需要）
                .csrf(csrf -> csrf.disable())
                // CORS 配置
                .cors(Customizer.withDefaults())
                // 基于 Token，不需要 Session
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 授权配置：白名单 URL 放行，其他所有请求需要认证
                .authorizeHttpRequests(auth -> auth
                        // OIDC Discovery 公开（标准 OIDC 客户端在未认证时拉取服务元数据）
                        .requestMatchers("/.well-known/openid-configuration").permitAll()
                        .requestMatchers(securityProperties.getIgnore().getUrls().toArray(new String[0])).permitAll()
                        .anyRequest().authenticated())
                // 异常处理
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler))
                // 登录配置（表单方式，处理 application/x-www-form-urlencoded 请求）
                // JSON 方式的登录由 AuthController.login() 处理
                .formLogin(form -> form
                        .loginProcessingUrl("/auth/form-login")
                        .successHandler(loginSuccessHandler)
                        .failureHandler(loginFailureHandler))
                // 登出配置
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .logoutSuccessHandler(logoutSuccessHandler))
                // 添加 JWT 认证过滤器
                .addFilterBefore(jwtAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class)
                // 添加动态权限鉴权过滤器（位于 AuthorizationFilter 之前，AccessDeniedException 由 ExceptionTranslationFilter 捕获）
                .addFilterBefore(dynamicAuthorizationFilter(), AuthorizationFilter.class);
        return http.build();
    }

    // ==================== 过滤器构建（不声明为 Bean，避免被容器重复注册到全局过滤器链） ====================

    private JwtAuthenticationFilter jwtAuthenticationFilter() {
        return new JwtAuthenticationFilter(jwtProperties, securityProperties, tokenServiceBeanHolder.getTokenService());
    }

    private DynamicAuthorizationFilter dynamicAuthorizationFilter() {
        return new DynamicAuthorizationFilter(dynamicPermissionCache, securityProperties);
    }
}