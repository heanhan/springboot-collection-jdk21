package com.example.minio.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / SpringDoc OpenAPI 文档配置。
 *
 * <p>本模块依赖公共 {@code springboot-starter-web}，其中已经引入 knife4j。启动后访问：</p>
 *
 * <ul>
 *     <li>http://localhost:8990/doc.html</li>
 *     <li>http://localhost:8990/swagger-ui/index.html</li>
 *     <li>http://localhost:8990/v3/api-docs</li>
 * </ul>
 *
 * <p>文档中每个 Controller 都按学习场景拆分，学习者可以直接在页面上触发上传、下载、预签名、
 * 分片合并等接口，不需要手写 curl。</p>
 */
@Configuration
public class MinioSwaggerConfig {

    @Bean
    public OpenAPI minioTutorialOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Spring Boot MinIO 对象存储学习教程")
                .description("覆盖桶管理、上传下载、预览、缩略图、预签名、浏览器直传、分片上传、元数据、生命周期等常见场景")
                .version("1.0"));
    }
}
