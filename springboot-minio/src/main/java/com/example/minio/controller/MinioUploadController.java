package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.dto.TextUploadRequest;
import com.example.minio.service.MinioBucketService;
import com.example.minio.service.MinioObjectService;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.vo.UploadResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 上传场景集合。
 *
 * <p>这里展示的是 Spring Boot 业务系统中“文件从哪里来”：</p>
 * <ul>
 *     <li>浏览器表单上传：最常见。</li>
 *     <li>程序生成文本/CSV 上传：无需本地临时文件。</li>
 *     <li>服务器本地文件上传：报表中心、视频转码结果入库。</li>
 *     <li>输入流上传：上游接口返回文件流，后端边接收边写 MinIO。</li>
 * </ul>
 */
@Tag(name = "03-上传场景", description = "表单上传、文本上传、服务器本地文件、流式上传、报表生成")
@RestController
@RequestMapping("/upload")
public class MinioUploadController {

    @Resource
    private MinioObjectService objectService;

    @Resource
    private MinioBucketService bucketService;

    @Resource
    private MinioTutorialProperties properties;

    @Operation(summary = "浏览器表单上传", description = "对应前端 input type=file，后端 MultipartFile")
    @PostMapping(value = "/basic", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<UploadResultVo> basic(@RequestParam MultipartFile file,
                                            @RequestParam(required = false) String bucket,
                                            @RequestParam(required = false) String prefix,
                                            @RequestParam(required = false) String objectName,
                                            @RequestParam(defaultValue = "false") boolean keepOriginalName,
                                            @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.uploadMultipartFile(file, bucket, prefix, objectName,
                keepOriginalName, overwrite, Map.of(), Map.of()));
    }

    @Operation(summary = "上传文本", description = "适合配置、笔记、协议、日志摘要")
    @PostMapping("/text")
    public ResultBody<UploadResultVo> text(@RequestBody TextUploadRequest request) {
        return ResultBody.success(objectService.uploadText(request));
    }

    @Operation(summary = "上传服务器本地文件", description = "只能访问 minio-tutorial.local-file-root 配置目录下的文件，防止任意路径读取")
    @PostMapping("/local")
    public ResultBody<UploadResultVo> local(@Parameter(description = "相对 local-file-root 的文件路径，如 reports/a.csv")
                                            @RequestParam String relativePath,
                                            @RequestParam(required = false) String bucket,
                                            @RequestParam(required = false) String objectName,
                                            @RequestParam(defaultValue = "true") boolean overwrite) {
        return ResultBody.success(objectService.uploadLocalFile(bucket, objectName, relativePath, overwrite));
    }

    @Operation(summary = "准备服务器本地示例文件", description = "在 local-file-root 下创建 sample/import.txt，便于测试本地上传")
    @PostMapping("/prepare-local-sample")
    public ResultBody<Map<String, String>> prepareLocalSample(@RequestParam(defaultValue = "sample/import.txt") String relativePath) {
        try {
            java.nio.file.Path root = java.nio.file.Paths.get(properties.localFileRoot()).toAbsolutePath().normalize();
            java.nio.file.Files.createDirectories(root);
            java.nio.file.Path file = root.resolve(relativePath).normalize();
            if (!file.startsWith(root)) {
                throw new com.example.common.exceptins.BizException(1113, "本地路径非法");
            }
            java.nio.file.Files.createDirectories(file.getParent());
            java.nio.file.Files.writeString(file, "Created by springboot-minio tutorial at " + System.currentTimeMillis(), StandardCharsets.UTF_8);
            Map<String, String> result = new LinkedHashMap<>();
            result.put("localPath", file.toString());
            result.put("relativePath", relativePath);
            result.put("next", "POST /upload/local?relativePath=" + MinioObjectUtils.encodePath(relativePath));
            return ResultBody.success(result);
        } catch (Exception exception) {
            throw com.example.minio.util.MinioExecution.map("创建本地示例文件", exception);
        }
    }

    @Operation(summary = "流式上传", description = "后端不先保存本地临时文件，而是把输入流写入 MinIO")
    @PostMapping("/stream")
    public ResultBody<UploadResultVo> stream(@RequestParam String objectName,
                                             @RequestParam(required = false) String bucket,
                                             @RequestParam(defaultValue = "1024") int repeatTimes,
                                             @RequestParam(defaultValue = "false") boolean unknownSize) {
        byte[] bytes = generateStreamBytes(Math.max(1, Math.min(repeatTimes, 100000)));
        InputStream inputStream = new ByteArrayInputStream(bytes);
        return ResultBody.success(objectService.uploadStream(
                bucket,
                objectName,
                bytes.length,
                "text/plain",
                unknownSize,
                () -> inputStream
        ));
    }

    @Operation(summary = "生成 CSV 报表并上传", description = "对应导出中心：查询数据库后生成 CSV，上传 MinIO 给用户下载")
    @PostMapping("/report")
    public ResultBody<UploadResultVo> report(@RequestParam(defaultValue = "reports/sales.csv") String objectName,
                                             @RequestParam(required = false) String bucket,
                                             @RequestParam(defaultValue = "10") int rowCount) {
        StringBuilder csv = new StringBuilder();
        csv.append('﻿');
        csv.append("日期,区域,销售额,状态\n");
        for (int i = 1; i <= Math.max(1, Math.min(rowCount, 10000)); i++) {
            csv.append("2026-12-0").append(i % 9 + 1)
                    .append(",区域").append(i % 5 + 1)
                    .append(",").append(i * 1000)
                    .append(",SUCCESS\n");
        }
        String targetBucket = bucket == null ? properties.exportBucket() : bucket;
        return ResultBody.success(objectService.uploadBytes(targetBucket, objectName,
                csv.toString().getBytes(StandardCharsets.UTF_8), "text/csv",
                Map.of("biz", "export-report"), Map.of("type", "export")));
    }

    @Operation(summary = "批量上传多个文件", description = "对应前端 input type=file multiple，后端 MultipartFile[]")
    @PostMapping(value = "/multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<List<UploadResultVo>> multiple(@RequestParam("files") MultipartFile[] files,
                                                     @RequestParam(required = false) String bucket,
                                                     @RequestParam(required = false) String prefix,
                                                     @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.uploadMultiple(files, bucket, prefix, overwrite));
    }

    @Operation(summary = "上传到临时目录并设置自动清理", description = "演示临时文件：上传到 tempBucket，并给 temp 前缀配置生命周期")
    @PostMapping(value = "/temp", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<UploadResultVo> temp(@RequestParam MultipartFile file,
                                           @RequestParam(defaultValue = "1") int expireDays) {
        int days = Math.max(1, Math.min(expireDays, 3650));
        bucketService.createBucket(properties.tempBucket(), null);
        bucketService.setPrefixExpiration(properties.tempBucket(), "temp/", days);
        String prefix = "temp/" + MinioObjectUtils.safeFileName(file.getOriginalFilename());
        UploadResultVo result = objectService.uploadMultipartFile(file, properties.tempBucket(), prefix, null,
                false, true, Map.of("expire-days", String.valueOf(days)), Map.of("type", "temp"));
        return ResultBody.success(result);
    }

    /**
     * 生成一段可重复读取的流内容，避免每次 supplier 调用都复用同一个已关闭的流。
     */
    private byte[] generateStreamBytes(int repeatTimes) {
        StringBuilder builder = new StringBuilder(repeatTimes * 32);
        for (int i = 0; i < repeatTimes; i++) {
            builder.append("line-").append(i).append("-springboot-minio-stream-upload\n");
        }
        return builder.toString().getBytes(StandardCharsets.UTF_8);
    }
}
