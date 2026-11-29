package com.example.portal.model.vo;

import java.time.LocalDateTime;

public record PortalMessage(
        Long id,
        String title,
        String content,
        String type,
        LocalDateTime time,
        boolean read,
        String link
) {
}
