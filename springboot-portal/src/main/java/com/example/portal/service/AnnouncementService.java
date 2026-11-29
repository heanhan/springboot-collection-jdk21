package com.example.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.common.enums.CommonEnum;
import com.example.common.exceptins.BizException;
import com.example.portal.dto.AnnouncementSaveRequest;
import com.example.portal.entity.PortalAnnouncement;
import com.example.portal.entity.PortalTodo;
import com.example.portal.entity.PortalUserAnnouncement;
import com.example.portal.mapper.PortalAnnouncementMapper;
import com.example.portal.mapper.PortalTodoMapper;
import com.example.portal.mapper.PortalUserAnnouncementMapper;
import com.example.portal.model.vo.MessageSummary;
import com.example.portal.model.vo.PageResult;
import com.example.portal.model.vo.PortalMessage;
import com.example.oauth.security.starter.UserContextHolder;
import com.example.oauth.security.starter.OAuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnnouncementService {

    private final PortalAnnouncementMapper announcementMapper;
    private final PortalUserAnnouncementMapper readMapper;
    private final PortalTodoMapper todoMapper;

    public AnnouncementService(PortalAnnouncementMapper announcementMapper,
                               PortalUserAnnouncementMapper readMapper,
                               PortalTodoMapper todoMapper) {
        this.announcementMapper = announcementMapper;
        this.readMapper = readMapper;
        this.todoMapper = todoMapper;
    }

    public PageResult<PortalAnnouncement> page(Long userId, long page, long size, boolean unreadOnly) {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<PortalAnnouncement> wrapper = new LambdaQueryWrapper<PortalAnnouncement>()
                .eq(PortalAnnouncement::getStatus, 1)
                .le(PortalAnnouncement::getPublishTime, now)
                .and(value -> value.isNull(PortalAnnouncement::getExpireTime)
                        .or().gt(PortalAnnouncement::getExpireTime, now))
                .orderByDesc(PortalAnnouncement::getPinned)
                .orderByDesc(PortalAnnouncement::getPublishTime);
        if (unreadOnly) {
            wrapper.notExists("SELECT 1 FROM portal_user_announcement ua "
                    + "WHERE ua.announcement_id = portal_announcement.id AND ua.user_id = {0}", userId);
        }
        Page<PortalAnnouncement> result = announcementMapper.selectPage(new Page<>(page, size), wrapper);
        markRead(userId, result.getRecords());
        return PageResult.from(result);
    }

    public PageResult<PortalAnnouncement> adminPage(Long userId, long page, long size,
                                                   String keyword, Integer status) {
        Page<PortalAnnouncement> result = announcementMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<PortalAnnouncement>()
                        .eq(status != null, PortalAnnouncement::getStatus, status)
                        .and(StringUtils.hasText(keyword), wrapper -> wrapper
                                .like(PortalAnnouncement::getTitle, keyword)
                                .or().like(PortalAnnouncement::getContent, keyword))
                        .orderByDesc(PortalAnnouncement::getPinned)
                        .orderByDesc(PortalAnnouncement::getPublishTime)
                        .orderByDesc(PortalAnnouncement::getId));
        markRead(userId, result.getRecords());
        return PageResult.from(result);
    }

    public PortalAnnouncement detail(Long userId, Long id) {
        PortalAnnouncement announcement = published(id);
        announcement.setRead(readMapper.selectCount(new LambdaQueryWrapper<PortalUserAnnouncement>()
                .eq(PortalUserAnnouncement::getUserId, userId)
                .eq(PortalUserAnnouncement::getAnnouncementId, id)) > 0);
        return announcement;
    }

    @Transactional
    public void read(Long userId, Long id) {
        published(id);
        if (readMapper.selectCount(new LambdaQueryWrapper<PortalUserAnnouncement>()
                .eq(PortalUserAnnouncement::getUserId, userId)
                .eq(PortalUserAnnouncement::getAnnouncementId, id)) == 0) {
            PortalUserAnnouncement read = new PortalUserAnnouncement();
            read.setUserId(userId);
            read.setAnnouncementId(id);
            read.setReadTime(LocalDateTime.now());
            readMapper.insert(read);
        }
    }

    public long unreadCount(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        Long count = announcementMapper.selectCount(new LambdaQueryWrapper<PortalAnnouncement>()
                .eq(PortalAnnouncement::getStatus, 1)
                .le(PortalAnnouncement::getPublishTime, now)
                .and(value -> value.isNull(PortalAnnouncement::getExpireTime)
                        .or().gt(PortalAnnouncement::getExpireTime, now))
                .notExists("SELECT 1 FROM portal_user_announcement ua "
                        + "WHERE ua.announcement_id = portal_announcement.id AND ua.user_id = {0}", userId));
        return count == null ? 0 : count;
    }

    @Transactional
    public PortalAnnouncement create(AnnouncementSaveRequest request) {
        OAuthUser user = UserContextHolder.getRequired();
        PortalAnnouncement announcement = new PortalAnnouncement();
        apply(announcement, request);
        announcement.setPublisherId(user.getUserId());
        announcement.setPublisherName(user.getNickname());
        announcement.setStatus(defaultValue(request.status(), 0));
        announcement.setPublishTime(request.publishTime() != null
                ? request.publishTime()
                : announcement.getStatus() == 1
                        ? LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS) : null);
        announcementMapper.insert(announcement);
        return announcement;
    }

    @Transactional
    public PortalAnnouncement update(Long id, AnnouncementSaveRequest request) {
        PortalAnnouncement announcement = requireAnnouncement(id);
        apply(announcement, request);
        announcement.setStatus(defaultValue(request.status(), announcement.getStatus()));
        if (announcement.getStatus() == 1 && announcement.getPublishTime() == null) {
            announcement.setPublishTime(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        }
        announcementMapper.updateById(announcement);
        return announcement;
    }

    @Transactional
    public PortalAnnouncement changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(CommonEnum.PARAM_ERROR);
        }
        PortalAnnouncement announcement = requireAnnouncement(id);
        announcement.setStatus(status);
        if (status == 1 && announcement.getPublishTime() == null) {
            announcement.setPublishTime(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        }
        announcementMapper.updateById(announcement);
        return announcement;
    }

    @Transactional
    public void delete(Long id) {
        requireAnnouncement(id);
        readMapper.delete(new LambdaQueryWrapper<PortalUserAnnouncement>()
                .eq(PortalUserAnnouncement::getAnnouncementId, id));
        announcementMapper.deleteById(id);
    }

    public MessageSummary messages(Long userId) {
        List<PortalAnnouncement> announcements = announcementMapper.selectList(
                new LambdaQueryWrapper<PortalAnnouncement>()
                        .eq(PortalAnnouncement::getStatus, 1)
                        .le(PortalAnnouncement::getPublishTime, LocalDateTime.now())
                        .and(value -> value.isNull(PortalAnnouncement::getExpireTime)
                                .or().gt(PortalAnnouncement::getExpireTime, LocalDateTime.now()))
                        .orderByDesc(PortalAnnouncement::getPinned)
                        .orderByDesc(PortalAnnouncement::getPublishTime)
                        .last("LIMIT 20"));
        Set<Long> readIds = readMapper.selectList(new LambdaQueryWrapper<PortalUserAnnouncement>()
                        .eq(PortalUserAnnouncement::getUserId, userId)
                        .in(PortalUserAnnouncement::getAnnouncementId,
                                announcements.stream().map(PortalAnnouncement::getId).toList()))
                .stream().map(PortalUserAnnouncement::getAnnouncementId).collect(Collectors.toSet());
        List<PortalMessage> items = new ArrayList<>();
        announcements.forEach(item -> items.add(new PortalMessage(
                item.getId(), item.getTitle(), item.getContent(), "ANNOUNCEMENT",
                item.getPublishTime(), readIds.contains(item.getId()),
                "/messages/announcements/" + item.getId())));
        List<PortalTodo> todos = todoMapper.selectList(new LambdaQueryWrapper<PortalTodo>()
                .eq(PortalTodo::getUserId, userId)
                .eq(PortalTodo::getCompleted, 0)
                .orderByAsc(PortalTodo::getDueDate)
                .orderByDesc(PortalTodo::getCreateTime)
                .last("LIMIT 20"));
        todos.forEach(item -> items.add(new PortalMessage(
                item.getId(), item.getTitle(), item.getDescription(), "TODO",
                item.getCreateTime(), false, "/todos")));
        items.sort(Comparator.comparing(PortalMessage::time,
                Comparator.nullsLast(Comparator.reverseOrder())));
        long unreadTodos = todoMapper.selectCount(new LambdaQueryWrapper<PortalTodo>()
                .eq(PortalTodo::getUserId, userId)
                .eq(PortalTodo::getCompleted, 0));
        return new MessageSummary(unreadCount(userId), unreadTodos, items);
    }

    private void markRead(Long userId, List<PortalAnnouncement> announcements) {
        if (announcements.isEmpty()) {
            return;
        }
        Set<Long> readIds = readMapper.selectList(new LambdaQueryWrapper<PortalUserAnnouncement>()
                        .eq(PortalUserAnnouncement::getUserId, userId)
                        .in(PortalUserAnnouncement::getAnnouncementId,
                                announcements.stream().map(PortalAnnouncement::getId).toList()))
                .stream().map(PortalUserAnnouncement::getAnnouncementId).collect(Collectors.toSet());
        announcements.forEach(item -> item.setRead(readIds.contains(item.getId())));
    }

    private PortalAnnouncement published(Long id) {
        PortalAnnouncement announcement = requireAnnouncement(id);
        LocalDateTime now = LocalDateTime.now();
        if (announcement.getStatus() != 1 || announcement.getPublishTime() == null
                || announcement.getPublishTime().isAfter(now)
                || (announcement.getExpireTime() != null && !announcement.getExpireTime().isAfter(now))) {
            throw new BizException(404, "公告不存在或已过期");
        }
        return announcement;
    }

    private PortalAnnouncement requireAnnouncement(Long id) {
        PortalAnnouncement announcement = announcementMapper.selectById(id);
        if (announcement == null) {
            throw new BizException(404, "公告不存在");
        }
        return announcement;
    }

    private void apply(PortalAnnouncement announcement, AnnouncementSaveRequest request) {
        announcement.setTitle(request.title().trim());
        announcement.setContent(request.content().trim());
        announcement.setType(defaultValue(request.type(), "NOTICE"));
        announcement.setLevel(defaultValue(request.level(), "INFO"));
        announcement.setPinned(defaultValue(request.pinned(), 0));
        if (request.publishTime() != null) {
            announcement.setPublishTime(request.publishTime().truncatedTo(ChronoUnit.SECONDS));
        }
        announcement.setExpireTime(request.expireTime() != null
                ? request.expireTime().truncatedTo(ChronoUnit.SECONDS)
                : null);
    }

    private <T> T defaultValue(T value, T defaultValue) {
        return value == null ? defaultValue : value;
    }
}
