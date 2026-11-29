package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.dto.AnnouncementSaveRequest;
import com.example.portal.dto.StatusRequest;
import com.example.portal.entity.PortalAnnouncement;
import com.example.portal.model.vo.MessageSummary;
import com.example.portal.model.vo.PageResult;
import com.example.oauth.security.starter.UserContextHolder;
import com.example.portal.service.AnnouncementService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping("/announcements")
    public ResultBody<PageResult<PortalAnnouncement>> announcements(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        Long userId = UserContextHolder.getRequired().getUserId();
        return ResultBody.success(announcementService.page(userId, page, size, unreadOnly));
    }

    @GetMapping("/announcements/admin/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PageResult<PortalAnnouncement>> adminAnnouncements(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        Long userId = UserContextHolder.getRequired().getUserId();
        return ResultBody.success(announcementService.adminPage(userId, page, size, keyword, status));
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

    @PutMapping("/announcements/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalAnnouncement> update(
            @PathVariable Long id,
            @Valid @RequestBody AnnouncementSaveRequest request) {
        return ResultBody.success(announcementService.update(id, request));
    }

    @PutMapping("/announcements/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalAnnouncement> status(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request) {
        return ResultBody.success(announcementService.changeStatus(id, request.status()));
    }

    @DeleteMapping("/announcements/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<Void> delete(@PathVariable Long id) {
        announcementService.delete(id);
        return ResultBody.success();
    }
}
