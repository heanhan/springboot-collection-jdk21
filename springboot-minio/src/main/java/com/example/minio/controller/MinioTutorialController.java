package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.service.MinioBucketService;
import com.example.minio.service.MinioObjectService;
import com.example.minio.vo.BucketSummaryVo;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.StorageStatsVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教程导航与初始化接口。
 *
 * <p>打开应用后可以先调用这些接口建立整体认识：</p>
 * <ol>
 *     <li>{@code /tutorial/config}：查看应用配置和示例桶，不暴露密钥。</li>
 *     <li>{@code /tutorial/init-buckets}：一键创建教程桶。</li>
 *     <li>{@code /tutorial/check}：连接 MinIO 并返回桶列表，验证服务是否可访问。</li>
 *     <li>{@code /tutorial/index}：所有学习场景与推荐调用顺序。</li>
 * </ol>
 */
@Tag(name = "00-教程入口", description = "MinIO 学习示例导航、环境检查与初始化")
@RestController
@RequestMapping("/tutorial")
public class MinioTutorialController {

    @Resource
    private MinioBucketService bucketService;

    @Resource
    private MinioObjectService objectService;

    @Resource
    private MinioTutorialProperties properties;

    @Operation(summary = "教程场景导航", description = "返回每个场景的接口路径和建议学习顺序")
    @GetMapping("/index")
    public ResultBody<Map<String, List<String>>> index() {
        Map<String, List<String>> scenarios = new LinkedHashMap<>();
        scenarios.put("1-桶管理", List.of(
                "/bucket/list",
                "/bucket/create?bucket=demo-bucket",
                "/bucket/exists?bucket=demo-bucket",
                "/bucket/stats",
                "/bucket/public-read?bucket=demo-bucket",
                "/bucket/versioning?bucket=demo-bucket&enabled=true",
                "/bucket/lifecycle?bucket=minio-temp&prefix=uploads&days=1",
                "/bucket/delete?bucket=demo-bucket&force=true"
        ));
        scenarios.put("2-基础上传", List.of(
                "/upload/basic",
                "/upload/text",
                "/upload/report",
                "/upload/stream",
                "/upload/local",
                "/upload/multiple"
        ));
        scenarios.put("3-文件查看", List.of(
                "/object/list?bucket=default-buckets",
                "/object/folders?bucket=default-buckets",
                "/object/stat?bucket=default-buckets&objectName=demo.txt",
                "/object/text-preview?bucket=default-buckets&objectName=demo.txt",
                "/object/download?bucket=default-buckets&objectName=demo.txt",
                "/object/preview?bucket=default-buckets&objectName=demo.txt",
                "/object/download-to-local?bucket=default-buckets&objectName=demo.txt"
        ));
        scenarios.put("4-文件维护", List.of(
                "/object/copy",
                "/object/move",
                "/object/delete",
                "/object/delete-prefix",
                "/object/recycle-move",
                "/object/recycle-restore"
        ));
        scenarios.put("5-安全访问", List.of(
                "/access/presign-get",
                "/access/presign-put",
                "/access/form-upload",
                "/bucket/public-read"
        ));
        scenarios.put("6-大文件分片", List.of(
                "/chunk/init",
                "/chunk/upload",
                "/chunk/progress/{sessionId}",
                "/chunk/merge",
                "/chunk/abort/{sessionId}"
        ));
        scenarios.put("7-头像图片", List.of(
                "/image/avatar",
                "/image/upload",
                "/image/thumb"
        ));
        scenarios.put("8-元数据标签版本", List.of(
                "/metadata/user-metadata",
                "/metadata/tags",
                "/metadata/versions"
        ));
        return ResultBody.success(scenarios);
    }

    @Operation(summary = "查看教程配置", description = "返回脱敏后的 MinIO 地址、示例桶、上传限制、分片配置")
    @GetMapping("/config")
    public ResultBody<Map<String, Object>> config() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("publicBaseUrl", properties.publicBaseUrl());
        config.put("defaultBucket", properties.defaultBucket());
        config.put("avatarBucket", properties.avatarBucket());
        config.put("documentBucket", properties.documentBucket());
        config.put("publicBucket", properties.publicBucket());
        config.put("tempBucket", properties.tempBucket());
        config.put("exportBucket", properties.exportBucket());
        config.put("chunkBucket", properties.chunkBucket());
        config.put("localFileRoot", properties.localFileRoot());
        config.put("downloadRoot", properties.downloadRoot());
        config.put("maxUploadSizeReadable", humanSize(properties.maxUploadSize()));
        config.put("chunkPartSizeReadable", humanSize(properties.chunkPartSize()));
        config.put("allowedExtensions", properties.allowedExtensions());
        config.put("allowedImageExtensions", properties.allowedImageExtensions());
        config.put("note", "accessKey / secretKey 不返回，避免泄露；如需查看请看 application-dev.yml，仅限本地学习使用");
        return ResultBody.success(config);
    }

    @Operation(summary = "初始化教程桶", description = "创建默认桶、头像桶、文档桶、公共桶、临时桶、导出桶、分片桶")
    @PostMapping("/init-buckets")
    public ResultBody<List<BucketSummaryVo>> initBuckets() {
        return ResultBody.success(bucketService.ensureTutorialBuckets());
    }

    @Operation(summary = "连接检查", description = "列出 MinIO 桶，若失败说明服务未启动或网络不可达")
    @GetMapping("/check")
    public ResultBody<Map<String, Object>> check() {
        List<BucketSummaryVo> buckets = bucketService.listBuckets();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("connected", true);
        result.put("bucketCount", buckets.size());
        result.put("buckets", buckets);
        return ResultBody.success(result);
    }

    @Operation(summary = "存储容量统计", description = "遍历所有桶，统计文件数量和占用容量")
    @GetMapping("/stats")
    public ResultBody<StorageStatsVo> stats() {
        return ResultBody.success(bucketService.stats());
    }

    @Operation(summary = "快速创建演示文件", description = "在默认桶写入一个 demo.txt，方便继续练习列表、下载和预览")
    @PostMapping("/prepare-demo")
    public ResultBody<List<StorageObjectVo>> prepareDemo(
            @RequestParam(defaultValue = "default-buckets") String bucket,
            @RequestParam(defaultValue = "demo/hello.txt") String objectName) {
        objectService.uploadText(new com.example.minio.dto.TextUploadRequest(bucket, objectName,
                "Hello MinIO\nThis file is created by springboot-minio tutorial.", "text/plain", true,
                Map.of("biz", "tutorial"), Map.of("type", "demo")));
        List<StorageObjectVo> list = new ArrayList<>();
        list.add(objectService.statObject(bucket, objectName));
        return ResultBody.success(list);
    }

    private String humanSize(long bytes) {
        return com.example.minio.util.StorageFormatUtils.humanSize(bytes);
    }
}
