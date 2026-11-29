package com.example.oauth.entity;

import com.example.oauth.config.SnowflakeIdGenerator;
import lombok.Data;
import org.hibernate.annotations.GenericGenerator;

import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Date;

/**
 * OAuth 用户授权记录实体（同意页授权记忆）
 * <p>
 * 用户在授权确认页同意后，按（用户，客户端）记录已同意的授权范围；
 * 同一用户再次对该客户端发起授权且范围未扩大时，直接签发授权码而不再弹同意页。
 * 记录跨 SSO 会话持久，用户登出不会删除。
 */
@Data
@Entity
@Table(name = "oauth_approval")
public class OAuthApproval implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(generator = "snowflakeId")
    @GenericGenerator(name = "snowflakeId", type = SnowflakeIdGenerator.class)
    @Column(name = "id")
    private Long id;

    /** 授权用户 ID */
    @Column(name = "user_id")
    private Long userId;

    /** 客户端标识 */
    @Column(name = "client_id")
    private String clientId;

    /** 已同意的授权范围（空格分隔） */
    @Column(name = "scopes")
    private String scopes;

    /** 首次同意时间 */
    @Column(name = "create_time")
    private Date createTime;

    /** 最近一次同意时间（范围扩大时更新） */
    @Column(name = "update_time")
    private Date updateTime;
}
