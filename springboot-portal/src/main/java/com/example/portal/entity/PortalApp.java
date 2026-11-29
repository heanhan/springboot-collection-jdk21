package com.example.portal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("portal_app")
public class PortalApp extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String appKey;

    private String appCode;

    private String appName;

    private String description;

    private String icon;

    private String category;

    private String url;

    private String owner;

    private Integer status;

    private Integer sort;

    private Integer visible;

    private Integer ssoEnabled;

    private String healthPath;

    @TableField(exist = false)
    private Boolean favorited;

    @TableField(exist = false)
    private LocalDateTime lastVisitTime;

    @TableField(exist = false)
    private Long visitCount;
}
