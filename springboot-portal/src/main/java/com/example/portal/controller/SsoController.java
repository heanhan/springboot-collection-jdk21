package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.model.dto.SsoUserResponse;
import com.example.portal.service.AppService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 跨应用免登票据校验接口。
 * <p>
 * 目标应用（如学习门户）拿到 URL 上的 portal_ticket 后回查，只有一个必填参数，
 * 保留 GET 语义以便调用方直接透传地址栏参数。
 */
@RestController
@RequestMapping("/api/sso")
public class SsoController {

    @Resource
    private AppService appService;

    @GetMapping("/exchange")
    public ResultBody<SsoUserResponse> exchange(@RequestParam String ticket) {
        return ResultBody.success(appService.exchangeTicket(ticket));
    }
}
