package com.example.portal.model.dto;

import lombok.Data;

/**
 * 公告列表查询入参。
 */
@Data
public class AnnouncementQueryRequest {

    private long page = 1;

    private long size = 10;

    private boolean unreadOnly;
}
