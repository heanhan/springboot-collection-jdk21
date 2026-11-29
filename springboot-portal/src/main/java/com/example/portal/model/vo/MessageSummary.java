package com.example.portal.model.vo;

import java.util.List;

public record MessageSummary(
        long unreadAnnouncements,
        long unreadTodos,
        List<PortalMessage> items
) {
}
