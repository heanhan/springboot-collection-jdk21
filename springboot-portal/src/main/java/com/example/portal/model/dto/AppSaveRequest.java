package com.example.portal.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 应用新增/更新入参。
 */
@Data
public class AppSaveRequest {

    /** 更新时必填，新增时留空 */
    private Long id;

    @NotBlank(message = "应用标识不能为空")
    @Size(max = 64, message = "应用标识长度不能超过64")
    private String appKey;

    @NotBlank(message = "应用编码不能为空")
    @Size(max = 64, message = "应用编码长度不能超过64")
    private String appCode;

    @NotBlank(message = "应用名称不能为空")
    @Size(max = 128, message = "应用名称长度不能超过128")
    private String appName;

    @Size(max = 500, message = "应用描述长度不能超过500")
    private String description;

    private String icon;

    private String category;

    @NotBlank(message = "访问地址不能为空")
    @Size(max = 500, message = "访问地址长度不能超过500")
    private String url;

    private String owner;

    private Integer status;

    private Integer sort;

    private Integer visible;

    private Integer ssoEnabled;

    private String healthPath;
}
