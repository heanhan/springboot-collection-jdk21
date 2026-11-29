package com.example.oauth.oauth2;

import com.example.oauth.entity.OAuthClient;
import com.example.oauth.security.SecurityUser;
import com.example.oauth.security.UserDetailsServiceImpl;
import com.example.oauth.service.OAuthClientService;
import com.example.oauth.service.TokenService;
import com.example.oauth.vo.TokenVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;

/**
 * OAuth2 统一令牌端点（RFC 6749 Section 3.2）
 * <p>
 * POST /oauth/token 支持三种 grant_type：
 * 1. authorization_code：授权码换取双 Token（支持 PKCE S256 校验）；
 * 2. refresh_token：刷新令牌旋转续期（旧刷新令牌进黑名单）；
 * 3. client_credentials：客户端机器令牌（M2M）。
 * 客户端认证支持 HTTP Basic 头与表单参数两种方式（Basic 优先）。
 * 响应为标准 {access_token, token_type, expires_in, refresh_token, scope}，
 * 授权范围含 openid（OIDC）时额外返回 id_token；
 * 错误为 {error, error_description}（见 {@link OAuth2ExceptionHandler}）。
 * 该端点在白名单中放行（依靠客户端凭证自身鉴权）。
 */
@Slf4j
@RestController
@RequestMapping("/oauth")
@Tag(name = "OAuth 令牌端点")
public class OAuthTokenController {

    private final OAuthClientService clientService;
    private final OAuthCodeService codeService;
    private final TokenService tokenService;
    private final UserDetailsServiceImpl userDetailsService;

    /** OIDC 保留 scope */
    private static final String SCOPE_OPENID = "openid";

    public OAuthTokenController(OAuthClientService clientService,
                                OAuthCodeService codeService,
                                TokenService tokenService,
                                UserDetailsServiceImpl userDetailsService) {
        this.clientService = clientService;
        this.codeService = codeService;
        this.tokenService = tokenService;
        this.userDetailsService = userDetailsService;
    }

    @PostMapping(value = "/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Operation(summary = "统一令牌端点（authorization_code / refresh_token / client_credentials）")
    public OAuthTokenVO token(HttpServletRequest request, @RequestParam Map<String, String> params) {
        String grantType = params.get("grant_type");
        if (!StringUtils.hasText(grantType)) {
            throw new OAuth2Exception("invalid_request", "grant_type 不能为空");
        }

        // 客户端凭证：优先 HTTP Basic 头，其次表单参数
        String clientId = params.get("client_id");
        String clientSecret = params.get("client_secret");
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Basic ")) {
            String decoded = new String(Base64.getDecoder().decode(header.substring("Basic ".length())), StandardCharsets.UTF_8);
            int idx = decoded.indexOf(':');
            if (idx < 0) {
                throw new OAuth2Exception("invalid_client", "Basic 客户端凭证格式错误", 401);
            }
            clientId = decoded.substring(0, idx);
            clientSecret = decoded.substring(idx + 1);
        }

        if ("authorization_code".equals(grantType)) {
            return authorizationCode(clientId, clientSecret, params);
        }
        if ("refresh_token".equals(grantType)) {
            return refreshToken(clientId, clientSecret, params);
        }
        if ("client_credentials".equals(grantType)) {
            return clientCredentials(clientId, clientSecret);
        }
        throw new OAuth2Exception("unsupported_grant_type", "不支持的授权模式: " + grantType);
    }

    // ==================== authorization_code ====================

    /**
     * 授权码模式：校验 code / redirect_uri / PKCE 后按授权用户签发双 Token
     */
    private OAuthTokenVO authorizationCode(String clientId, String clientSecret, Map<String, String> params) {
        OAuthClient client = clientService.authenticateClient(clientId, clientSecret, "authorization_code");

        OAuthCodeInfo info = codeService.consumeCode(params.get("code"));
        if (info == null) {
            throw new OAuth2Exception("invalid_grant", "授权码无效或已过期");
        }
        if (!client.getClientId().equals(info.getClientId())) {
            throw new OAuth2Exception("invalid_grant", "授权码与客户端不匹配");
        }
        String redirectUri = params.get("redirect_uri");
        if (!info.getRedirectUri().equals(redirectUri)) {
            throw new OAuth2Exception("invalid_grant", "redirect_uri 与授权时不一致");
        }
        // PKCE 校验（授权时携带 code_challenge 则必须提供匹配的 code_verifier）
        if (StringUtils.hasText(info.getCodeChallenge())) {
            String verifier = params.get("code_verifier");
            if (!StringUtils.hasText(verifier)) {
                throw new OAuth2Exception("invalid_grant", "缺少 code_verifier");
            }
            if (!s256(verifier).equals(info.getCodeChallenge())) {
                throw new OAuth2Exception("invalid_grant", "PKCE 校验失败");
            }
        }

        SecurityUser user = userDetailsService.loadUserById(info.getUserId());
        if (user == null) {
            throw new OAuth2Exception("invalid_grant", "授权用户不存在或已禁用");
        }
        Collection<String> scopes = StringUtils.hasText(info.getScope())
                ? Arrays.asList(info.getScope().split(" ")) : Collections.<String>emptyList();
        TokenVO tokenVO = tokenService.generateDualToken(user, client.getClientId(), scopes);
        log.info("客户端 [{}] 以授权码为用户 [{}] 换取双 Token 成功", clientId, user.getUsername());
        OAuthTokenVO.OAuthTokenVOBuilder builder = OAuthTokenVO.builder()
                .accessToken(tokenVO.getAccessToken())
                .tokenType("Bearer")
                .expiresIn(tokenVO.getAccessExpiresIn())
                .refreshToken(tokenVO.getRefreshToken())
                .scope(info.getScope());
        // OIDC：授权范围含 openid 时签发 ID Token（nonce 原样带回）
        if (scopes.contains(SCOPE_OPENID)) {
            builder.idToken(tokenService.generateIdToken(user, client.getClientId(), info.getNonce(), scopes));
        }
        return builder.build();
    }

    // ==================== refresh_token ====================

    /**
     * 刷新令牌模式：复用现有旋转 + 黑名单逻辑
     * <p>
     * RFC 6749 §6：刷新令牌只能由签发它的客户端使用，这里校验令牌中的 client_id 与当前认证客户端一致，
     * 防止持有效凭证的客户端刷新其他客户端（或门户自身登录）签发的令牌。
     */
    private OAuthTokenVO refreshToken(String clientId, String clientSecret, Map<String, String> params) {
        clientService.authenticateClient(clientId, clientSecret, "refresh_token");
        String refreshToken = params.get("refresh_token");
        if (!StringUtils.hasText(refreshToken)) {
            throw new OAuth2Exception("invalid_request", "refresh_token 不能为空");
        }
        Map<String, Object> claims = tokenService.parseToken(refreshToken);
        if (claims == null) {
            throw new OAuth2Exception("invalid_grant", "刷新令牌无效或已过期");
        }
        Object tokenClientId = claims.get("client_id");
        if (tokenClientId == null || !clientId.equals(tokenClientId.toString())) {
            log.warn("客户端 [{}] 尝试使用不属于它的刷新令牌（令牌 client_id={}），已拒绝", clientId, tokenClientId);
            throw new OAuth2Exception("invalid_grant", "刷新令牌与客户端不匹配");
        }
        TokenVO tokenVO = tokenService.refreshAccessToken(refreshToken);
        if (tokenVO == null) {
            throw new OAuth2Exception("invalid_grant", "刷新令牌无效或已过期");
        }
        String scope = resolveScopeClaim(tokenVO.getAccessToken());
        OAuthTokenVO.OAuthTokenVOBuilder builder = OAuthTokenVO.builder()
                .accessToken(tokenVO.getAccessToken())
                .tokenType("Bearer")
                .expiresIn(tokenVO.getAccessExpiresIn())
                .refreshToken(tokenVO.getRefreshToken())
                .scope(scope);
        // OIDC：原授权范围含 openid 时刷新响应也附带新 ID Token（刷新流程不再携带 nonce）
        if (scope != null && Arrays.asList(scope.split(" ")).contains(SCOPE_OPENID)) {
            Object userId = claims.get("userId");
            SecurityUser user = userId == null ? null : userDetailsService.loadUserById(Long.valueOf(userId.toString()));
            if (user != null) {
                builder.idToken(tokenService.generateIdToken(user, clientId, null, Arrays.asList(scope.split(" "))));
            }
        }
        return builder.build();
    }

    // ==================== client_credentials ====================

    /**
     * 客户端模式：复用现有机器令牌签发逻辑（无刷新令牌）
     */
    @SuppressWarnings("unchecked")
    private OAuthTokenVO clientCredentials(String clientId, String clientSecret) {
        TokenVO tokenVO = clientService.issueToken(clientId, clientSecret);
        String scope = null;
        Map<String, Object> claims = tokenService.parseToken(tokenVO.getAccessToken());
        if (claims != null && claims.get("scopes") instanceof Collection) {
            scope = String.join(" ", (Collection<String>) claims.get("scopes"));
        }
        return OAuthTokenVO.builder()
                .accessToken(tokenVO.getAccessToken())
                .tokenType("Bearer")
                .expiresIn(tokenVO.getAccessExpiresIn())
                .scope(scope)
                .build();
    }

    // ==================== 私有方法 ====================

    /**
     * 从新签发的 Access Token 中读取 scope claim（刷新时保留原授权范围）
     */
    private String resolveScopeClaim(String accessToken) {
        Map<String, Object> claims = tokenService.parseToken(accessToken);
        if (claims != null && claims.get("scope") != null) {
            return claims.get("scope").toString();
        }
        return null;
    }

    /**
     * PKCE S256：BASE64URL-ENCODE(SHA256(code_verifier))
     */
    private String s256(String verifier) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 必然支持，不会发生
            throw new IllegalStateException(e);
        }
    }
}