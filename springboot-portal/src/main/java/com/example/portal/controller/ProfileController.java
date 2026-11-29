package com.example.portal.controller;

import com.example.common.result.ResultBody;
import com.example.portal.dto.OAuthUserInfo;
import com.example.portal.service.OAuthGatewayService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final OAuthGatewayService oauthService;

    public ProfileController(OAuthGatewayService oauthService) {
        this.oauthService = oauthService;
    }

    @GetMapping
    public ResultBody<OAuthUserInfo> profile(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return ResultBody.success(oauthService.currentUser(authorization));
    }
}
