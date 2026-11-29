package com.example.oauth.security.starter;

import com.alibaba.fastjson2.JSONObject;
import com.example.common.result.ResultBody;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 下游服务统一鉴权自动装配。
 * 引入本 starter 并配置 oauth.security.jwk-uri 后，服务即具备：
 * JWK 离线验签（RS256）→ tokenType/Redis 登录态校验 → OAuthUser 上下文 → @CurrentUser 参数注入。
 * 业务代码无需编写任何 Security 配置；oauth.security.enabled=false 可整体关闭。
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(SecurityFilterChain.class)
@ConditionalOnProperty(prefix = "oauth.security", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(OAuthSecurityProperties.class)
@EnableMethodSecurity
@Import(OAuthSecurityExceptionHandler.class)
public class OAuthSecurityAutoConfiguration {

    /**
     * 统一安全过滤链：STATELESS + 白名单 + JWT 资源服务器 + 用户上下文过滤器。
     */
    @Bean
    public SecurityFilterChain oauthSecurityFilterChain(HttpSecurity http,
                                                        OAuthSecurityProperties properties,
                                                        ObjectProvider<StringRedisTemplate> redisProvider) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                // 如服务自定义 CorsConfigurationSource Bean 则自动生效，否则不附加 CORS 处理
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    List<String> ignoreUrls = properties.getIgnoreUrls();
                    if (ignoreUrls != null && !ignoreUrls.isEmpty()) {
                        auth.requestMatchers(ignoreUrls.toArray(new String[0])).permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint(unauthorizedEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler()))
                .oauth2ResourceServer(oauth2 -> oauth2
                        // 令牌无效/缺失时也走统一 ResultBody JSON（覆盖资源服务器默认的空 body 入口点）
                        .authenticationEntryPoint(unauthorizedEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler())
                        .jwt(jwt -> jwt
                                .decoder(jwtDecoder(properties, redisProvider))
                                .jwtAuthenticationConverter(new OAuthUserJwtConverter())))
                // 认证完成后写入用户上下文（私有方法创建，避免 Servlet 双注册）
                .addFilterAfter(new UserContextFilter(), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 注册 @CurrentUser 参数解析器。
     */
    @Bean
    public WebMvcConfigurer currentUserArgumentResolverConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
                resolvers.add(new CurrentUserArgumentResolver());
            }
        };
    }

    /**
     * JWK 公钥验签解码器：RS256 + 有效期 + tokenType=access + 可选 Redis 登录态校验。
     */
    private JwtDecoder jwtDecoder(OAuthSecurityProperties properties,
                                  ObjectProvider<StringRedisTemplate> redisProvider) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri(properties.getJwkUri())
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(JwtValidators.createDefault());
        validators.add(tokenTypeValidator());
        StringRedisTemplate redisTemplate = redisProvider.getIfAvailable();
        if (properties.isRedisCheckEnabled() && redisTemplate != null) {
            validators.add(new OAuthTokenRedisValidator(redisTemplate));
        }
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    /**
     * 仅接受用户访问令牌（拒绝 refresh / client 令牌直接访问业务接口）。
     */
    private OAuth2TokenValidator<Jwt> tokenTypeValidator() {
        return new OAuth2TokenValidator<Jwt>() {
            @Override
            public OAuth2TokenValidatorResult validate(Jwt token) {
                if (!"access".equals(token.getClaimAsString("tokenType"))) {
                    return OAuth2TokenValidatorResult.failure(
                            new OAuth2Error("invalid_token", "令牌类型无效", null));
                }
                return OAuth2TokenValidatorResult.success();
            }
        };
    }

    /**
     * 401：未认证 / 令牌无效，输出统一 ResultBody JSON。
     */
    private AuthenticationEntryPoint unauthorizedEntryPoint() {
        return (request, response, authException) -> writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, "未认证或令牌已失效");
    }

    /**
     * 403：已认证但权限不足，输出统一 ResultBody JSON。
     */
    private AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) -> writeJson(response, HttpServletResponse.SC_FORBIDDEN, "无访问权限");
    }

    private void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        ResultBody<Object> body = new ResultBody<>();
        body.setCode(status);
        body.setMessage(message);
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(JSONObject.toJSONString(body));
    }
}