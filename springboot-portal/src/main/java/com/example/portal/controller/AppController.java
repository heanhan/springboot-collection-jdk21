package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.dto.AppSaveRequest;
import com.example.portal.dto.StatusRequest;
import com.example.portal.dto.VisitResponse;
import com.example.portal.entity.PortalApp;
import com.example.portal.model.vo.PageResult;
import com.example.portal.service.AppService;
import jakarta.servlet.http.HttpServletRequest;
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

import java.util.List;

@RestController
@RequestMapping("/api")
public class AppController {

    private final AppService appService;

    public AppController(AppService appService) {
        this.appService = appService;
    }

    @GetMapping("/apps")
    public ResultBody<List<PortalApp>> apps(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        return ResultBody.success(appService.list(keyword, category));
    }

    @GetMapping("/apps/admin/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PageResult<PortalApp>> adminApps(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return ResultBody.success(appService.adminPage(page, size, keyword, status));
    }

    @GetMapping("/apps/{id}")
    public ResultBody<PortalApp> detail(@PathVariable Long id) {
        return ResultBody.success(appService.detail(id));
    }

    @PostMapping("/apps")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalApp> create(@Valid @RequestBody AppSaveRequest request) {
        return ResultBody.success(appService.create(request));
    }

    @PutMapping("/apps/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalApp> update(@PathVariable Long id,
                                        @Valid @RequestBody AppSaveRequest request) {
        return ResultBody.success(appService.update(id, request));
    }

    @DeleteMapping("/apps/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<Void> delete(@PathVariable Long id) {
        appService.delete(id);
        return ResultBody.success();
    }

    @PutMapping("/apps/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalApp> status(@PathVariable Long id,
                                        @Valid @RequestBody StatusRequest request) {
        return ResultBody.success(appService.changeStatus(id, request.status()));
    }

    @PostMapping("/apps/{id}/favorite")
    public ResultBody<Void> favorite(@PathVariable Long id) {
        appService.favorite(id, true);
        return ResultBody.success();
    }

    @DeleteMapping("/apps/{id}/favorite")
    public ResultBody<Void> unfavorite(@PathVariable Long id) {
        appService.favorite(id, false);
        return ResultBody.success();
    }

    @GetMapping("/favorites")
    public ResultBody<List<PortalApp>> favorites() {
        return ResultBody.success(appService.favorites());
    }

    @GetMapping("/recents")
    public ResultBody<List<PortalApp>> recents() {
        return ResultBody.success(appService.recents());
    }

    @PostMapping("/apps/{id}/visit")
    public ResultBody<VisitResponse> visit(@PathVariable Long id, HttpServletRequest request) {
        request.setAttribute("portal.appId", id);
        return ResultBody.success(appService.visit(id));
    }
}
