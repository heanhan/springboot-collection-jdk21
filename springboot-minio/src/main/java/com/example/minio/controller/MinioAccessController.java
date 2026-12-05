package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.service.MinioAccessService;
import com.example.minio.vo.PresignedFormVo;
import com.example.minio.vo.PresignedUrlVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 预签名访问与浏览器直传场景。
 *
 * <p>真实项目常见诉求：</p>
 * <ul>
 *     <li>私有桶文件不能永久公开，但希望生成一个 5 分钟有效的分享链接。</li>
 *     <li>大文件不经过业务服务器，浏览器直接从预签名 PUT URL 上传到 MinIO。</li>
 *     <li>前端用 FormData 直传对象存储，后端只负责签发表单字段。</li>
 * </ul>
 */
@Tag(name = "05-临时访问与直传", description = "GET 预签名、PUT 预签名、表单直传、匿名直链")
@RestController
@RequestMapping("/access")
public class MinioAccessController {

    @Resource
    private MinioAccessService accessService;

    @Operation(summary = "生成 GET 预签名 URL", description = "适合临时分享私有文件、前端展示私有图片")
    @GetMapping("/presign-get")
    public ResultBody<PresignedUrlVo> presignGet(@RequestParam(required = false) String bucket,
                                                 @RequestParam String objectName,
                                                 @Parameter(description = "有效期秒数，默认读取配置")
                                                 @RequestParam(required = false) Integer expiresSeconds) {
        return ResultBody.success(accessService.presignGet(bucket, objectName, expiresSeconds));
    }

    @Operation(summary = "生成 PUT 预签名 URL", description = "客户端可直接 PUT 文件到 MinIO，不经过 Spring Boot")
    @GetMapping("/presign-put")
    public ResultBody<PresignedUrlVo> presignPut(@RequestParam(required = false) String bucket,
                                                 @RequestParam String objectName,
                                                 @RequestParam(required = false) Integer expiresSeconds) {
        return ResultBody.success(accessService.presignPut(bucket, objectName, expiresSeconds));
    }

    @Operation(summary = "生成浏览器表单直传签名", description = "返回 action 和 fields，前端 append 到 FormData")
    @GetMapping("/form-upload")
    public ResultBody<PresignedFormVo> formUpload(@RequestParam(required = false) String bucket,
                                                  @RequestParam(required = false) String objectName,
                                                  @RequestParam(required = false) Integer expiresMinutes) {
        return ResultBody.success(accessService.presignForm(bucket, objectName, expiresMinutes));
    }

    @Operation(summary = "生成匿名直链", description = "只有桶开放公开读时才能访问；私有桶请用预签名 URL")
    @PostMapping("/direct-url")
    public ResultBody<String> directUrl(@RequestParam(required = false) String bucket,
                                        @RequestParam String objectName) {
        return ResultBody.success(accessService.directUrl(bucket, objectName));
    }
}
