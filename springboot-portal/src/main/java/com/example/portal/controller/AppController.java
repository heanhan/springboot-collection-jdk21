package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.dto.AppQueryRequest;
import com.example.portal.model.dto.AppSaveRequest;
import com.example.portal.model.dto.IdRequest;
import com.example.portal.model.dto.PageQueryRequest;
import com.example.portal.model.dto.StatusRequest;
import com.example.portal.model.dto.VisitResponse;
import com.example.portal.entity.PortalApp;
import com.example.portal.model.vo.PageResult;
import com.example.portal.service.AppService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 门户应用接口：仅使用 GET 与 POST，多参数查询统一走 POST 请求体。
 */
@RestController
@RequestMapping("/api")
public class AppController {

    @Resource
    private AppService appService;

    /** 门户首页应用目录 */
    @PostMapping("/apps/list")
    public ResultBody<List<PortalApp>> apps(@RequestBody AppQueryRequest request) {
        return ResultBody.success(appService.list(request.getKeyword(), request.getCategory()));
    }

    @PostMapping("/apps/admin/page")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PageResult<PortalApp>> adminApps(@RequestBody PageQueryRequest request) {
        return ResultBody.success(appService.adminPage(
                request.getPage(), request.getSize(), request.getKeyword(), request.getStatus()));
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

    @PostMapping("/apps/update")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalApp> update(@Valid @RequestBody AppSaveRequest request) {
        return ResultBody.success(appService.update(request.getId(), request));
    }

    @PostMapping("/apps/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<Void> delete(@RequestBody IdRequest request) {
        appService.delete(request.getId());
        return ResultBody.success();
    }

    @PostMapping("/apps/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResultBody<PortalApp> status(@Valid @RequestBody StatusRequest request) {
        return ResultBody.success(appService.changeStatus(request.getId(), request.getStatus()));
    }

    @PostMapping("/apps/{id}/favorite")
    public ResultBody<Void> favorite(@PathVariable Long id) {
        appService.favorite(id, true);
        return ResultBody.success();
    }

    @PostMapping("/apps/{id}/unfavorite")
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

    /** 访问应用并签发一次性 SSO 票据，appId 写入请求属性供拦截器记录访问日志 */
    @PostMapping("/apps/{id}/visit")
    public ResultBody<VisitResponse> visit(@PathVariable Long id, HttpServletRequest request) {
        request.setAttribute("portal.appId", id);
        return ResultBody.success(appService.visit(id));
    }
}
