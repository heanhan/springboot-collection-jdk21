package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.dto.KeyValueRequest;
import com.example.minio.service.MinioBucketService;
import com.example.minio.vo.BucketSummaryVo;
import com.example.minio.vo.StorageStatsVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 桶管理场景示例。
 *
 * <p>学习要点：</p>
 * <ul>
 *     <li>桶相当于对象存储里的顶层容器，名称在 MinIO 实例内唯一。</li>
 *     <li>生产环境通常按“业务域 + 安全等级”拆桶，而不是所有文件塞一个桶。</li>
 *     <li>公开资源桶需要设置匿名读取策略；私有桶应只通过后端鉴权或预签名 URL 访问。</li>
 *     <li>版本控制、生命周期、标签是对象存储治理能力的入口。</li>
 * </ul>
 */
@Tag(name = "01-桶管理", description = "创建桶、删除桶、公开策略、版本控制、生命周期、标签、统计")
@RestController
@RequestMapping("/bucket")
public class MinioBucketController {

    @Resource
    private MinioBucketService bucketService;

    @Operation(summary = "列出所有桶")
    @GetMapping("/list")
    public ResultBody<List<BucketSummaryVo>> list() {
        return ResultBody.success(bucketService.listBuckets());
    }

    @Operation(summary = "创建桶", description = "已存在时不会报错，方便教程反复执行")
    @PostMapping("/create")
    public ResultBody<BucketSummaryVo> create(@Parameter(description = "桶名") @RequestParam String bucket,
                                              @Parameter(description = "可选区域，本地 MinIO 一般留空")
                                              @RequestParam(required = false) String region) {
        return ResultBody.success(bucketService.createBucket(bucket, region));
    }

    @Operation(summary = "判断桶是否存在")
    @GetMapping("/exists")
    public ResultBody<Boolean> exists(@RequestParam String bucket) {
        return ResultBody.success(bucketService.exists(bucket));
    }

    @Operation(summary = "删除桶", description = "force=true 会先删除桶内所有对象，适合教程清理")
    @DeleteMapping("/delete")
    public ResultBody<Void> delete(@RequestParam String bucket,
                                   @RequestParam(defaultValue = "false") boolean force) {
        bucketService.deleteBucket(bucket, force);
        return ResultBody.success();
    }

    @Operation(summary = "设置桶为公开只读", description = "演示公共头像、图片、静态资源的匿名直链访问")
    @PutMapping("/public-read")
    public ResultBody<String> publicRead(@RequestParam String bucket) {
        bucketService.createBucket(bucket, null);
        bucketService.setPublicRead(bucket);
        return ResultBody.success("桶已开放匿名读取：GET " + bucket + "/*");
    }

    @Operation(summary = "查看桶策略")
    @GetMapping("/policy")
    public ResultBody<String> policy(@RequestParam String bucket) {
        return ResultBody.success(bucketService.getPolicy(bucket));
    }

    @Operation(summary = "恢复私有访问", description = "删除桶策略后，匿名直链不再可访问")
    @DeleteMapping("/policy")
    public ResultBody<Void> clearPolicy(@RequestParam String bucket) {
        bucketService.clearPolicy(bucket);
        return ResultBody.success();
    }

    @Operation(summary = "开启或暂停版本控制")
    @PutMapping("/versioning")
    public ResultBody<String> versioning(@RequestParam String bucket,
                                         @RequestParam(defaultValue = "true") boolean enabled) {
        bucketService.setVersioning(bucket, enabled);
        return ResultBody.success(bucketService.getVersioning(bucket));
    }

    @Operation(summary = "查看版本控制状态")
    @GetMapping("/versioning")
    public ResultBody<String> getVersioning(@RequestParam String bucket) {
        return ResultBody.success(bucketService.getVersioning(bucket));
    }

    @Operation(summary = "给目录前缀设置过期时间", description = "常用于 temp/ 或 chunk/ 临时目录自动清理")
    @PutMapping("/lifecycle")
    public ResultBody<Void> lifecycle(@RequestParam String bucket,
                                      @RequestParam String prefix,
                                      @RequestParam(defaultValue = "1") int days) {
        bucketService.createBucket(bucket, null);
        bucketService.setPrefixExpiration(bucket, prefix, days);
        return ResultBody.success();
    }

    @Operation(summary = "查看生命周期规则")
    @GetMapping("/lifecycle")
    public ResultBody<List<Map<String, Object>>> lifecycleRules(@RequestParam String bucket) {
        return ResultBody.success(bucketService.listLifecycleRules(bucket));
    }

    @Operation(summary = "删除生命周期配置")
    @DeleteMapping("/lifecycle")
    public ResultBody<Void> deleteLifecycle(@RequestParam String bucket) {
        bucketService.deleteLifecycle(bucket);
        return ResultBody.success();
    }

    @Operation(summary = "设置桶标签")
    @PutMapping("/tags")
    public ResultBody<Void> tags(@RequestParam String bucket, @RequestBody KeyValueRequest request) {
        bucketService.createBucket(bucket, null);
        bucketService.setTags(bucket, request.values());
        return ResultBody.success();
    }

    @Operation(summary = "查询桶标签")
    @GetMapping("/tags")
    public ResultBody<Map<String, String>> getTags(@RequestParam String bucket) {
        return ResultBody.success(bucketService.getTags(bucket));
    }

    @Operation(summary = "存储容量统计", description = "按桶统计对象数量和容量，适合做管理后台的文件存储看板")
    @GetMapping("/stats")
    public ResultBody<StorageStatsVo> stats() {
        return ResultBody.success(bucketService.stats());
    }

    @Operation(summary = "删除桶标签")
    @DeleteMapping("/tags")
    public ResultBody<Void> deleteTags(@RequestParam String bucket) {
        bucketService.deleteTags(bucket);
        return ResultBody.success();
    }
}
