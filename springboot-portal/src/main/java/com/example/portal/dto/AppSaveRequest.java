package com.example.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AppSaveRequest(
        @NotBlank(message = "应用标识不能为空")
        @Size(max = 64, message = "应用标识长度不能超过64")
        String appKey,
        @NotBlank(message = "应用编码不能为空")
        @Size(max = 64, message = "应用编码长度不能超过64")
        String appCode,
        @NotBlank(message = "应用名称不能为空")
        @Size(max = 128, message = "应用名称长度不能超过128")
        String appName,
        @Size(max = 500, message = "应用描述长度不能超过500")
        String description,
        String icon,
        String category,
        @NotBlank(message = "访问地址不能为空")
        @Size(max = 500, message = "访问地址长度不能超过500")
        String url,
        String owner,
        Integer status,
        Integer sort,
        Integer visible,
        Integer ssoEnabled,
        String healthPath
) {
}
