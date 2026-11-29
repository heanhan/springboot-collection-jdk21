package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.dto.SsoUserResponse;
import com.example.portal.service.AppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sso")
public class SsoController {

    private final AppService appService;

    public SsoController(AppService appService) {
        this.appService = appService;
    }

    @GetMapping("/exchange")
    public ResultBody<SsoUserResponse> exchange(@RequestParam String ticket) {
        return ResultBody.success(appService.exchangeTicket(ticket));
    }
}
