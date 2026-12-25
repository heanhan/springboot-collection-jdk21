package com.example.portal.model.dto;

import lombok.Data;

/**
 * 验证码查询结果。
 */
@Data
public class CaptchaResponse {

    private String captchaKey;

    private String captchaImage;

    private Long expireSeconds;

    private Boolean enabled;
}
