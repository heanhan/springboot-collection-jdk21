package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.dto.AnnouncementQueryRequest;
import com.example.portal.model.dto.AnnouncementSaveRequest;
import com.example.portal.model.dto.IdRequest;
import com.example.portal.model.dto.PageQueryRequest;
import com.example.portal.model.dto.StatusRequest;
import com.example.portal.entity.PortalAnnouncement;
import com.example.portal.model.vo.MessageSummary;
import com.example.portal.model.vo.PageResult;
import com.example.oauth.security.starter.UserContextHolder;
import com.example.portal.service.AnnouncementService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公告与消息中心接口：仅使用 GET 与 POST，多参数查询统一走 POST 请求体。
 */
@RestController
@RequestMapping("/api")
public class AnnouncementController {

    @Resource
    private AnnouncementService announcementService;

    @PostMapping("/announcements/page")
    public ResultBody<PageResult<PortalAnnouncement>> announcements(
            @RequestBody AnnouncementQueryRequest request) {
        Long userId = UserContextHolder.getRequired().getUserId();
        return ResultBody.success(announcementService.page(
                userId, request.getPage(), request.getSize(), request.isUnreadOnly()));
    }

    @PostMapping("/announcements/admin/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PageResult<PortalAnnouncement>> adminAnnouncements(
            @RequestBody PageQueryRequest request) {
        Long userId = UserContextHolder.getRequired().getUserId();
        return ResultBody.success(announcementService.adminPage(
                userId, request.getPage(), request.getSize(), request.getKeyword(), request.getStatus()));
    }

    @GetMapping("/announcements/{id}")
    public ResultBody<PortalAnnouncement> detail(@PathVariable Long id) {
        return ResultBody.success(announcementService.detail(
                UserContextHolder.getRequired().getUserId(), id));
    }

    @PostMapping("/announcements/{id}/read")
    public ResultBody<Void> read(@PathVariable Long id) {
        announcementService.read(UserContextHolder.getRequired().getUserId(), id);
        return ResultBody.success();
    }

    @GetMapping("/messages")
    public ResultBody<MessageSummary> messages() {
        return ResultBody.success(announcementService.messages(
                UserContextHolder.getRequired().getUserId()));
    }

    @PostMapping("/announcements")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalAnnouncement> create(
            @Valid @RequestBody AnnouncementSaveRequest request) {
        return ResultBody.success(announcementService.create(request));
    }

    @PostMapping("/announcements/update")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalAnnouncement> update(
            @Valid @RequestBody AnnouncementSaveRequest request) {
        return ResultBody.success(announcementService.update(request.getId(), request));
    }

    @PostMapping("/announcements/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalAnnouncement> status(@Valid @RequestBody StatusRequest request) {
        return ResultBody.success(announcementService.changeStatus(request.getId(), request.getStatus()));
    }

    @PostMapping("/announcements/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<Void> delete(@RequestBody IdRequest request) {
        announcementService.delete(request.getId());
        return ResultBody.success();
    }
}
