package com.example.portal.service;

import com.example.portal.model.dto.AppSaveRequest;
import com.example.portal.model.dto.SsoUserResponse;
import com.example.portal.model.dto.StatusRequest;
import com.example.portal.model.dto.VisitResponse;
import com.example.portal.entity.PortalApp;
import com.example.portal.model.vo.PageResult;

import java.util.List;

/**
 * 门户应用管理服务：目录检索、后台维护、收藏/最近访问与 SSO 票据签发。
 */
public interface AppService {

    List<PortalApp> list(String keyword, String category);

    PortalApp detail(Long id);

    PageResult<PortalApp> adminPage(long page, long size, String keyword, Integer status);

    PortalApp create(AppSaveRequest request);

    PortalApp update(Long id, AppSaveRequest request);

    void delete(Long id);

    PortalApp changeStatus(Long id, Integer status);

    void favorite(Long id, boolean add);

    List<PortalApp> favorites();

    List<PortalApp> recents();

    VisitResponse visit(Long id);

    SsoUserResponse exchangeTicket(String ticket);
}
