package com.example.oauth.oauth2;

import com.example.oauth.entity.OAuthApproval;
import com.example.oauth.entity.OAuthClient;
import com.example.oauth.repository.OAuthApprovalRepository;
import com.example.oauth.repository.OAuthClientRepository;
import com.example.oauth.security.SecurityUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * OAuth2 授权码端点（RFC 6749 Section 4.1，浏览器 SSO 链路）
 * <p>
 * 由 SecurityConfig 的 Chain 1（Session + formLogin）接管：
 * 1. GET /oauth/authorize：未登录时重定向到 /sso-login.html，登录后跳回本端点；
 *    校验通过后重定向到授权确认页 /sso-consent.html；若该用户已同意过此客户端且本次范围未扩大
 *    （授权记忆），则直接签发授权码回跳客户端，不再弹同意页（prompt=consent 可强制弹）；
 * 2. GET /oauth/authorize/info：供确认页渲染客户端与授权范围信息；
 * 3. POST /oauth/authorize/approve：用户确认/拒绝授权，确认则生成一次性授权码并记录授权记忆，
 *    返回携带 code+state（或 error）的重定向 URL，由前端跳转回客户端。
 * <p>
 * OIDC 兼容：scope 支持保留值 openid（无需客户端注册），nonce 参数随授权码透传到 ID Token。
 */
@Slf4j
@RestController
@RequestMapping("/oauth/authorize")
@Tag(name = "OAuth2 授权码端点")
public class OAuthAuthorizeController {

    private final OAuthClientRepository clientRepository;
    private final OAuthApprovalRepository approvalRepository;
    private final OAuthCodeService codeService;

    public OAuthAuthorizeController(OAuthClientRepository clientRepository,
                                   OAuthApprovalRepository approvalRepository,
                                   OAuthCodeService codeService) {
        this.clientRepository = clientRepository;
        this.approvalRepository = approvalRepository;
        this.codeService = codeService;
    }

    /** OIDC 保留 scope，无需客户端注册即可请求 */
    private static final Set<String> OIDC_RESERVED_SCOPES =
            new LinkedHashSet<>(Arrays.asList("openid", "profile", "email"));

    /** prompt 参数值：强制弹同意页 */
    private static final String PROMPT_CONSENT = "consent";

    // ==================== GET /oauth/authorize ====================

    /**
     * 授权入口：校验参数后重定向到授权确认页
     */
    @GetMapping
    @Operation(summary = "授权入口（授权码模式）")
    public void authorize(@RequestParam(value = "response_type", required = false) String responseType,
                          @RequestParam("client_id") String clientId,
                          @RequestParam("redirect_uri") String redirectUri,
                          @RequestParam(value = "scope", required = false) String scope,
                          @RequestParam(value = "state", required = false) String state,
                          @RequestParam(value = "code_challenge", required = false) String codeChallenge,
                          @RequestParam(value = "code_challenge_method", required = false) String codeChallengeMethod,
                          @RequestParam(value = "nonce", required = false) String nonce,
                          @RequestParam(value = "prompt", required = false) String prompt,
                          HttpServletResponse response) throws IOException {
        // 客户端与回调地址校验失败时不能重定向（RFC 6749 Section 4.1.2.1），直接返回错误
        OAuthClient client = validateClientAndRedirect(clientId, redirectUri);

        String resolvedScope;
        try {
            if (!"code".equals(responseType)) {
                throw new OAuth2Exception("unsupported_response_type", "仅支持 response_type=code");
            }
            resolvedScope = resolveScope(client, scope);
            if (StringUtils.hasText(codeChallenge)
                    && StringUtils.hasText(codeChallengeMethod) && !"S256".equals(codeChallengeMethod)) {
                throw new OAuth2Exception("invalid_request", "PKCE 仅支持 S256 算法");
            }
        } catch (OAuth2Exception e) {
            // 回调地址已校验通过，其余错误按协议重定向回客户端
            redirectError(response, redirectUri, e.getError(), e.getErrorDescription(), state);
            return;
        }

        // 授权记忆：该用户已同意过此客户端且本次范围未扩大（且未要求强制确认），直接签发授权码回跳
        SecurityUser user = currentUser();
        if (canSkipConsent(user, clientId, resolvedScope, prompt)) {
            String code = codeService.createCode(user.getUserId(), clientId, redirectUri, resolvedScope, codeChallenge, nonce);
            log.info("用户 [{}] 已授权过客户端 [{}]，跳过同意页直接签发授权码，scope: {}", user.getUsername(), clientId, resolvedScope);
            redirectWithCode(response, redirectUri, code, state);
            return;
        }

        // 重定向到授权确认页，透传全部授权参数
        Map<String, String> params = new LinkedHashMap<>();
        params.put("client_id", clientId);
        params.put("redirect_uri", redirectUri);
        params.put("scope", resolvedScope);
        params.put("state", state);
        params.put("code_challenge", codeChallenge);
        params.put("nonce", nonce);
        response.sendRedirect(buildUrl("/sso-consent.html", params));
    }

    // ==================== GET /oauth/authorize/info ====================

    /**
     * 授权确认页渲染信息：客户端名称、授权范围、当前登录用户
     */
    @GetMapping("/info")
    @Operation(summary = "授权确认页信息")
    public Map<String, Object> info(@RequestParam("client_id") String clientId,
                                    @RequestParam("redirect_uri") String redirectUri,
                                    @RequestParam(value = "scope", required = false) String scope,
                                    @RequestParam(value = "state", required = false) String state) {
        OAuthClient client = validateClientAndRedirect(clientId, redirectUri);
        String resolvedScope = resolveScope(client, scope);
        SecurityUser user = currentUser();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("clientId", client.getClientId());
        result.put("clientName", StringUtils.hasText(client.getClientName()) ? client.getClientName() : client.getClientId());
        result.put("redirectUri", redirectUri);
        result.put("scopes", Arrays.asList(resolvedScope.split(" ")));
        result.put("state", state);
        result.put("username", user.getUsername());
        result.put("nickname", user.getNickname());
        return result;
    }

    // ==================== POST /oauth/authorize/approve ====================

    /**
     * 用户确认/拒绝授权：确认生成一次性授权码，拒绝返回 access_denied；
     * 响应携带最终重定向 URL，由前端跳转回客户端
     */
    @PostMapping("/approve")
    @Operation(summary = "确认/拒绝授权")
    public Map<String, String> approve(@RequestParam("client_id") String clientId,
                                       @RequestParam("redirect_uri") String redirectUri,
                                       @RequestParam(value = "scope", required = false) String scope,
                                       @RequestParam(value = "state", required = false) String state,
                                       @RequestParam(value = "code_challenge", required = false) String codeChallenge,
                                       @RequestParam(value = "nonce", required = false) String nonce,
                                       @RequestParam(value = "approve", defaultValue = "false") boolean approve) {
        OAuthClient client = validateClientAndRedirect(clientId, redirectUri);
        String resolvedScope = resolveScope(client, scope);
        SecurityUser user = currentUser();

        Map<String, String> params = new LinkedHashMap<>();
        if (approve) {
            String code = codeService.createCode(user.getUserId(), clientId, redirectUri, resolvedScope, codeChallenge, nonce);
            params.put("code", code);
            saveApproval(user.getUserId(), clientId, resolvedScope);
            log.info("用户 [{}] 同意授权客户端 [{}]，scope: {}", user.getUsername(), clientId, resolvedScope);
        } else {
            params.put("error", "access_denied");
            params.put("error_description", "用户拒绝授权");
            log.info("用户 [{}] 拒绝授权客户端 [{}]", user.getUsername(), clientId);
        }
        params.put("state", state);

        Map<String, String> result = new LinkedHashMap<>();
        result.put("redirectUrl", buildUrl(redirectUri, params));
        return result;
    }

    // ==================== 私有方法 ====================

    /**
     * 校验客户端与回调地址（回调地址与注册值精确匹配）
     */
    private OAuthClient validateClientAndRedirect(String clientId, String redirectUri) {
        OAuthClient client = clientRepository.findByClientId(clientId);
        if (client == null) {
            throw new OAuth2Exception("invalid_client", "客户端不存在: " + clientId);
        }
        if (client.getStatus() != null && client.getStatus() == 0) {
            throw new OAuth2Exception("unauthorized_client", "客户端已被禁用: " + clientId);
        }
        if (!StringUtils.hasText(client.getGrantTypes()) || !client.getGrantTypes().contains("authorization_code")) {
            throw new OAuth2Exception("unauthorized_client", "客户端未开通 authorization_code 授权模式");
        }
        if (!StringUtils.hasText(redirectUri) || !StringUtils.hasText(client.getRedirectUris())) {
            throw new OAuth2Exception("invalid_request", "redirect_uri 不能为空且客户端必须注册回调地址");
        }
        Set<String> registered = Arrays.stream(client.getRedirectUris().split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!registered.contains(redirectUri)) {
            throw new OAuth2Exception("invalid_request", "redirect_uri 与注册值不匹配");
        }
        return client;
    }

    /**
     * 校验并解析授权范围：请求 scope（空格分隔）必须是客户端注册 scope（逗号分隔）的子集，
     * 未请求时默认授予客户端全部注册 scope；OIDC 保留 scope（openid/profile/email）无需注册即可请求
     */
    private String resolveScope(OAuthClient client, String scope) {
        Set<String> registered = new LinkedHashSet<>();
        if (StringUtils.hasText(client.getScopes())) {
            registered.addAll(Arrays.stream(client.getScopes().split(","))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .collect(Collectors.toList()));
        }
        if (!StringUtils.hasText(scope)) {
            return String.join(" ", registered);
        }
        Set<String> requested = new LinkedHashSet<>(Arrays.asList(scope.trim().split("\\s+")));
        Set<String> toCheck = new LinkedHashSet<>(requested);
        toCheck.removeAll(OIDC_RESERVED_SCOPES);
        if (!registered.containsAll(toCheck)) {
            throw new OAuth2Exception("invalid_scope", "请求的授权范围超出客户端注册范围");
        }
        return String.join(" ", requested);
    }

    /**
     * 是否可跳过同意页：prompt=consent 不跳过；存在授权记录且请求范围（含 openid）是已同意范围的子集
     */
    private boolean canSkipConsent(SecurityUser user, String clientId, String requestedScope, String prompt) {
        if (StringUtils.hasText(prompt)
                && Arrays.asList(prompt.trim().split("\\s+")).contains(PROMPT_CONSENT)) {
            return false;
        }
        OAuthApproval approval = approvalRepository.findByUserIdAndClientId(user.getUserId(), clientId);
        if (approval == null || !StringUtils.hasText(approval.getScopes())) {
            return false;
        }
        Set<String> approved = new LinkedHashSet<>(Arrays.asList(approval.getScopes().trim().split("\\s+")));
        return approved.containsAll(splitScopes(requestedScope));
    }

    /**
     * 保存授权记忆：（用户，客户端）已有记录时取范围并集，避免较小范围的再次同意反而丢失之前的授权
     */
    private void saveApproval(Long userId, String clientId, String scope) {
        Date now = new Date();
        OAuthApproval approval = approvalRepository.findByUserIdAndClientId(userId, clientId);
        if (approval == null) {
            approval = new OAuthApproval();
            approval.setUserId(userId);
            approval.setClientId(clientId);
            approval.setScopes(scope);
            approval.setCreateTime(now);
        } else {
            Set<String> merged = new LinkedHashSet<>(splitScopes(approval.getScopes()));
            merged.addAll(splitScopes(scope));
            approval.setScopes(String.join(" ", merged));
        }
        approval.setUpdateTime(now);
        approvalRepository.save(approval);
    }

    /**
     * 空格分隔的 scope 串转集合（空串返回空集合）
     */
    private Set<String> splitScopes(String scope) {
        Set<String> result = new LinkedHashSet<>();
        if (StringUtils.hasText(scope)) {
            result.addAll(Arrays.asList(scope.trim().split("\\s+")));
        }
        return result;
    }

    /**
     * 携带授权码重定向回客户端
     */
    private void redirectWithCode(HttpServletResponse response, String redirectUri, String code, String state) throws IOException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("code", code);
        params.put("state", state);
        response.sendRedirect(buildUrl(redirectUri, params));
    }

    /**
     * 从 SecurityContext 获取当前登录用户（Chain 1 已保证认证）
     */
    private SecurityUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SecurityUser) {
            return (SecurityUser) authentication.getPrincipal();
        }
        throw new OAuth2Exception("access_denied", "用户未登录", 401);
    }

    /**
     * 按协议重定向错误回客户端
     */
    private void redirectError(HttpServletResponse response, String redirectUri,
                               String error, String errorDescription, String state) throws IOException {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("error", error);
        params.put("error_description", errorDescription);
        params.put("state", state);
        response.sendRedirect(buildUrl(redirectUri, params));
    }

    /**
     * 拼接 URL 查询参数（跳过空值，参数值 URL 编码）
     */
    private String buildUrl(String base, Map<String, String> params) {
        StringBuilder sb = new StringBuilder(base);
        boolean hasQuery = base.contains("?");
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (!StringUtils.hasText(entry.getValue())) {
                continue;
            }
            sb.append(hasQuery ? '&' : '?');
            hasQuery = true;
            sb.append(entry.getKey()).append('=');
            try {
                sb.append(URLEncoder.encode(entry.getValue(), "UTF-8"));
            } catch (java.io.UnsupportedEncodingException e) {
                // UTF-8 必然支持，不会发生
                throw new IllegalStateException(e);
            }
        }
        return sb.toString();
    }
}