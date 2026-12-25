package com.example.portal.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 消息中心统一条目（公告与待办合并展示）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortalMessage {

    private Long id;

    private String title;

    private String content;

    private String type;

    private LocalDateTime time;

    /** 是否已读，Lombok 生成 isRead() */
    private boolean read;

    private String link;
}
