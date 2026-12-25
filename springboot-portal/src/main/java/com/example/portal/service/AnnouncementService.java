package com.example.portal.service;

import com.example.portal.model.dto.AnnouncementSaveRequest;
import com.example.portal.model.dto.StatusRequest;
import com.example.portal.entity.PortalAnnouncement;
import com.example.portal.model.vo.MessageSummary;
import com.example.portal.model.vo.PageResult;

/**
 * 公告与消息中心服务，所有方法以 userId 限定数据归属。
 */
public interface AnnouncementService {

    PageResult<PortalAnnouncement> page(Long userId, long page, long size, boolean unreadOnly);

    PageResult<PortalAnnouncement> adminPage(Long userId, long page, long size, String keyword, Integer status);

    PortalAnnouncement detail(Long userId, Long id);

    void read(Long userId, Long id);

    long unreadCount(Long userId);

    PortalAnnouncement create(AnnouncementSaveRequest request);

    PortalAnnouncement update(Long id, AnnouncementSaveRequest request);

    PortalAnnouncement changeStatus(Long id, Integer status);

    void delete(Long id);

    MessageSummary messages(Long userId);
}
