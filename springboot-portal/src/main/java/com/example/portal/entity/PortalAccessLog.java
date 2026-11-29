package com.example.portal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("portal_access_log")
public class PortalAccessLog extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String traceId;

    private Long userId;

    private String username;

    private Long appId;

    private String method;

    private String uri;

    private String ip;

    private String userAgent;

    private Integer status;

    private Long durationMs;

    private String errorMsg;
}
