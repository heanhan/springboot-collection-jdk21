package com.example.oauth.security.starter;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * JWT → 认证主体转换器：解析授权中心 claims 构建 OAuthUser，
 * 角色加 ROLE_ 前缀、权限码原样映射为 authorities（供可选的 @PreAuthorize 使用）。
 */
public class OAuthUserJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = parseUserId(jwt.getClaim("userId"));
        String username = jwt.getClaimAsString("username");
        String nickname = jwt.getClaimAsString("nickname");
        Set<String> roles = toSet(jwt.getClaimAsStringList("roles"));
        Set<String> permissions = toSet(jwt.getClaimAsStringList("permissions"));

        OAuthUser user = OAuthUser.builder()
                .userId(userId)
                .username(username)
                .nickname(nickname)
                .roles(roles)
                .permissions(permissions)
                .clientId(jwt.getClaimAsString("client_id"))
                .scope(jwt.getClaimAsString("scope"))
                .tokenType(jwt.getClaimAsString("tokenType"))
                .jti(jwt.getId())
                .build();

        Collection<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }
        for (String permission : permissions) {
            authorities.add(new SimpleGrantedAuthority(permission));
        }

        // principal 覆写为 OAuthUser，业务侧可直接取用
        return new JwtAuthenticationToken(jwt, authorities, username) {
            @Override
            public Object getPrincipal() {
                return user;
            }
        };
    }

    private Long parseUserId(Object claim) {
        if (claim instanceof Number) {
            return ((Number) claim).longValue();
        }
        if (claim instanceof String) {
            return Long.valueOf((String) claim);
        }
        return null;
    }

    private Set<String> toSet(List<String> values) {
        return values == null ? new LinkedHashSet<>() : new LinkedHashSet<>(values);
    }
}