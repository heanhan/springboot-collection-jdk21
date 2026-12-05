package com.example.minio;

import com.example.minio.config.MinioTutorialProperties;
import com.example.web.exceptions.GlobalExceptionHandler;
import com.example.web.exceptions.ValidationExceptionHandle;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * MinIO + Spring Boot 对象存储学习应用启动类。
 *
 * <p><b>本模块目标</b>：不是只演示“上传一个文件、下载一个文件”，而是把 Spring Boot 项目中常见
 * 的对象存储业务场景串成一套可运行的学习示例，包括：</p>
 *
 * <ul>
 *     <li>桶（Bucket）管理：创建、删除、列举、是否存在、桶内文件统计</li>
 *     <li>对象（Object）管理：上传、下载、预览、复制、移动、重命名、删除、批量删除、目录浏览</li>
 *     <li>真实业务场景：用户头像、文档附件、导出报表、图片缩略图、临时文件、回收站</li>
 *     <li>安全访问：私有桶下载、预签名 GET/PUT、浏览器直传表单、匿名只读策略</li>
 *     <li>大文件处理：流式上传、自动分片上传、手工分片断点续传、合并分片、上传进度查询</li>
 *     <li>元数据管理：对象大小、Content-Type、ETag、用户自定义元数据、对象标签、版本历史</li>
 *     <li>生命周期：临时目录过期清理、桶策略、版本控制</li>
 * </ul>
 *
 * <p><b>包结构约定</b>：基础包为 {@code com.example.minio}。当前模块依赖
 * {@code mino-springboot-starter} 中的 {@code MinioClient} Bean 和 {@code MinioUtil}；
 * 本模块新增代码优先直接使用 {@code MinioClient}，这样学习者能看到 MinIO Java SDK 的原始 API，
 * 而不是只记住一层工具封装。</p>
 *
 * <p><b>启动前置条件</b>：MinIO 服务已启动，默认地址为 {@code http://172.16.75.105:9000}，
 * 账号 {@code root / 12345678}。本模块只读取本机 {@code application-dev.yml} 中的字面量配置，
 * 不使用任何 {@code ${...}} 占位符。</p>
 */
@SpringBootApplication
@EnableConfigurationProperties(MinioTutorialProperties.class)
public class MinioApplication {

    public static void main(String[] args) {
        SpringApplication.run(MinioApplication.class, args);
    }

    /**
     * Web starter 的全局异常处理器所在包不在本模块扫描路径内，这里显式注册为 Bean。
     * 这样 Controller 中抛出的 {@code BizException} 会被统一转换成 {@code ResultBody}。
     */
    @Bean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    /**
     * Jakarta Validation 参数校验异常处理器，同样需要显式注册。
     */
    @Bean
    public ValidationExceptionHandle validationExceptionHandle() {
        return new ValidationExceptionHandle();
    }
}
