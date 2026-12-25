package com.example.portal.service.impl;

import com.example.common.enums.CommonEnum;
import com.example.common.exceptins.BizException;
import com.example.portal.model.dto.CaptchaResponse;
import com.example.portal.model.dto.LoginRequest;
import com.example.portal.model.dto.OAuthUserInfo;
import com.example.portal.model.dto.TokenResponse;
import com.example.portal.service.OAuthGatewayService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;
import java.util.function.Supplier;

@Service
public class OAuthGatewayServiceImpl implements OAuthGatewayService {

    @Resource
    private RestClient restClient;
    @Resource
    private ObjectMapper objectMapper;

    @Override
    public TokenResponse login(LoginRequest request) {
        JsonNode node = execute(() -> restClient.post()
                .uri("/auth/login")
                .body(request)
                .retrieve()
                .body(JsonNode.class));
        return read(node, TokenResponse.class);
    }

    @Override
    public TokenResponse refresh(String refreshToken) {
        JsonNode node = execute(() -> restClient.post()
                .uri("/auth/refresh")
                .body(Map.of("refreshToken", refreshToken))
                .retrieve()
                .body(JsonNode.class));
        return read(node, TokenResponse.class);
    }

    @Override
    public CaptchaResponse captcha() {
        JsonNode node = execute(() -> restClient.get()
                .uri("/auth/captcha")
                .retrieve()
                .body(JsonNode.class));
        return read(node, CaptchaResponse.class);
    }

    @Override
    public OAuthUserInfo currentUser(String authorization) {
        JsonNode node = execute(() -> restClient.get()
                .uri("/auth/current")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve()
                .body(JsonNode.class));
        return read(node, OAuthUserInfo.class);
    }

    @Override
    public void logout(String authorization, String refreshToken) {
        execute(() -> restClient.post()
                .uri("/auth/logout")
                .headers(headers -> {
                    if (authorization != null && !authorization.isBlank()) {
                        headers.set(HttpHeaders.AUTHORIZATION, authorization);
                    }
                    if (refreshToken != null && !refreshToken.isBlank()) {
                        headers.set("Refresh-Token", refreshToken);
                    }
                })
                .retrieve()
                .body(JsonNode.class));
    }

    private <T> T read(JsonNode node, Class<T> type) {
        if (node == null) {
            throw new BizException(502, "认证中心未返回数据");
        }
        if (node.has("code") && node.path("code").asInt() != 200) {
            throw new BizException(node.path("code").asInt(), node.path("message").asText("认证失败"));
        }
        try {
            return objectMapper.treeToValue(node, type);
        } catch (Exception exception) {
            throw new BizException(502, "认证中心响应格式不正确");
        }
    }

    private JsonNode execute(Supplier<JsonNode> action) {
        try {
            return action.get();
        } catch (RestClientResponseException exception) {
            try {
                JsonNode node = objectMapper.readTree(exception.getResponseBodyAsString());
                if (node != null && node.has("code")) {
                    throw new BizException(node.path("code").asInt(),
                            node.path("message").asText("认证失败"));
                }
            } catch (BizException bizException) {
                throw bizException;
            } catch (Exception ignored) {
            }
            if (exception.getStatusCode().value() == 401) {
                throw new BizException(CommonEnum.UNAUTHORIZED);
            }
            throw new BizException(502, "认证中心响应异常");
        } catch (ResourceAccessException exception) {
            throw new BizException(503, "认证中心暂时不可用");
        }
    }
}
