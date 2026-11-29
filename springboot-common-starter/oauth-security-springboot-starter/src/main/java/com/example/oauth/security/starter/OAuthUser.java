package com.example.oauth.security.starter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * 当前登录用户模型（从授权中心签发的 JWT claims 解析）。
 * 下游服务统一使用本模型，不再各自定义用户主体。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthUser {

    /** 用户 ID */
    private Long userId;

    /** 用户名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 角色编码集合（不含 ROLE_ 前缀，如 ADMIN/USER） */
    private Set<String> roles;

    /** 权限码集合（如 sys:user:list） */
    private Set<String> permissions;

    /** 授权码模式签发时的客户端 ID（账密登录为 null） */
    private String clientId;

    /** 授权范围（空格分隔，账密登录为 null） */
    private String scope;

    /** 令牌类型（access） */
    private String tokenType;

    /** JWT 唯一标识 */
    private String jti;

    /**
     * 是否拥有指定角色。
     */
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }

    /**
     * 是否拥有指定权限码。
     */
    public boolean hasPermission(String permission) {
        return permissions != null && permissions.contains(permission);
    }
}