package com.example.portal.dto;

public record VisitResponse(
        String launchUrl,
        String ticket,
        long expiresIn
) {
}
