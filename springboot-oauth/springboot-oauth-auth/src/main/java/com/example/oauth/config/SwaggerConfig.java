package com.example.oauth.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 文档配置（springdoc + knife4j）
 * <p>
 * 文档入口：/doc.html（knife4j）、/swagger-ui/index.html（原生）、/v3/api-docs（JSON）
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI oauthOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("OAuth2.0 授权中心 API 文档")
                        .description("RBAC + OAuth2.0 授权中心微服务接口文档")
                        .version("1.0"))
                // 全局 Bearer JWT 认证（Authorization 请求头）
                .components(new Components().addSecuritySchemes("Authorization",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .in(SecurityScheme.In.HEADER)
                                .name("Authorization")))
                .addSecurityItem(new SecurityRequirement().addList("Authorization"));
    }
}