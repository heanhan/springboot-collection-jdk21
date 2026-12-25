package com.example.portal.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 消息中心汇总：未读公告、未读待办与合并后的消息列表。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageSummary {

    private long unreadAnnouncements;

    private long unreadTodos;

    private List<PortalMessage> items;
}
