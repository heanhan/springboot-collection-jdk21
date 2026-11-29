package com.example.portal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("portal_audit_log")
public class PortalAuditLog extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String traceId;

    private Long userId;

    private String username;

    private String module;

    private String action;

    private String description;

    private String method;

    private String uri;

    private Integer status;

    private Long durationMs;

    private String ip;
}
