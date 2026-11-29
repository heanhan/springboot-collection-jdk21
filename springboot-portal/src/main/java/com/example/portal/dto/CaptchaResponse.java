package com.example.portal.dto;

public record CaptchaResponse(
        String captchaKey,
        String captchaImage,
        Long expireSeconds,
        Boolean enabled
) {
}
