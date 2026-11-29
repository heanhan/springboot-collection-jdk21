package com.example.oauth.oauth2;

import com.example.oauth.config.JwtProperties;
import com.example.oauth.entity.SysUser;
import com.example.oauth.security.SecurityUser;
import com.example.oauth.service.UserService;
import com.example.oauth.vo.UserInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OIDC 兼容端点（OIDC Discovery + UserInfo）
 * <p>
 * 1. GET /.well-known/openid-configuration：OIDC 服务元数据，标准 OIDC 客户端（Spring Security oauth2-client、
 *    Grafana、Jenkins 等连接器）只需填 issuer 地址即可自动发现授权/令牌/用户信息/公钥端点；
 * 2. GET /userinfo：携带 Bearer access token 获取当前用户信息（OIDC 标准声明 + 角色/权限），
 *    由 SecurityConfig Chain 2 完成 JWT 鉴权。
 * <p>
 * 支持范围：授权码流程（response_type=code）、RS256 ID Token、PKCE S256；各端点地址 = jwt.issuer + 固定路径。
 */
@Tag(name = "OIDC 端点")
@RestController
public class OidcController {

    private final JwtProperties jwtProperties;
    private final UserService userService;

    public OidcController(JwtProperties jwtProperties, UserService userService) {
        this.jwtProperties = jwtProperties;
        this.userService = userService;
    }

    // ==================== GET /.well-known/openid-configuration ====================

    /**
     * OIDC Discovery：服务元数据
     */
    @GetMapping("/.well-known/openid-configuration")
    @Operation(summary = "OIDC Discovery（服务元数据）")
    public Map<String, Object> discovery() {
        String issuer = base();
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("issuer", issuer);
        meta.put("authorization_endpoint", issuer + "/oauth/authorize");
        meta.put("token_endpoint", issuer + "/oauth/token");
        meta.put("userinfo_endpoint", issuer + "/userinfo");
        meta.put("jwks_uri", issuer + "/.well-known/jwks.json");
        meta.put("response_types_supported", Collections.singletonList("code"));
        meta.put("subject_types_supported", Collections.singletonList("public"));
        meta.put("id_token_signing_alg_values_supported", Collections.singletonList("RS256"));
        meta.put("token_endpoint_auth_methods_supported", Arrays.asList("client_secret_basic", "client_secret_post"));
        meta.put("grant_types_supported", Arrays.asList("authorization_code", "refresh_token", "client_credentials"));
        meta.put("code_challenge_methods_supported", Collections.singletonList("S256"));
        // openid / profile / email 为 OIDC 保留 scope，无需客户端注册即可请求
        meta.put("scopes_supported", Arrays.asList("openid", "profile", "email"));
        meta.put("claims_supported", Arrays.asList("sub", "iss", "aud", "exp", "iat", "nonce", "azp",
                "name", "preferred_username", "picture", "email", "phone", "roles", "permissions"));
        return meta;
    }

    // ==================== GET /userinfo ====================

    /**
     * OIDC UserInfo：Bearer access token 对应的用户信息
     */
    @GetMapping("/userinfo")
    @Operation(summary = "OIDC UserInfo（当前用户信息）")
    public Map<String, Object> userinfo() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof SecurityUser)) {
            throw new OAuth2Exception("invalid_token", "需要有效的 access token", 401);
        }
        SecurityUser securityUser = (SecurityUser) authentication.getPrincipal();
        SysUser sysUser = userService.findById(securityUser.getUserId());
        if (sysUser == null) {
            throw new OAuth2Exception("invalid_token", "用户不存在或已禁用", 401);
        }
        UserInfoVO vo = userService.buildUserInfoVO(sysUser);
        boolean hasNickname = StringUtils.hasText(vo.getNickname());

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("sub", String.valueOf(vo.getUserId()));
        info.put("preferred_username", vo.getUsername());
        info.put("name", hasNickname ? vo.getNickname() : vo.getUsername());
        info.put("nickname", vo.getNickname());
        info.put("picture", vo.getAvatar());
        info.put("email", vo.getEmail());
        info.put("phone", vo.getPhone());
        info.put("roles", vo.getRoles());
        info.put("permissions", vo.getPermissions());
        return info;
    }

    // ==================== 私有方法 ====================

    /**
     * issuer 基地址（去掉末尾斜杠）
     */
    private String base() {
        String issuer = jwtProperties.getIssuer();
        if (issuer != null && issuer.endsWith("/")) {
            return issuer.substring(0, issuer.length() - 1);
        }
        return issuer;
    }
}
