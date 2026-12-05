package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.dto.KeyValueRequest;
import com.example.minio.service.MinioMetadataService;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.UploadResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 元数据、标签与版本场景。
 *
 * <p>学习价值：</p>
 * <ul>
 *     <li>User Metadata 适合存“这个文件是谁、因哪个业务上传”的轻量上下文。</li>
 *     <li>Object Tags 适合做治理规则，配合生命周期可按标签清理。</li>
 *     <li>版本控制适合覆盖更新频繁、又需要审计留痕的文件，比如合同、报表。</li>
 * </ul>
 */
@Tag(name = "07-元数据与版本", description = "用户元数据、对象标签、版本历史")
@RestController
@RequestMapping("/metadata")
public class MinioMetadataController {

    @Resource
    private MinioMetadataService metadataService;

    @Operation(summary = "查询用户自定义元数据")
    @GetMapping("/user-metadata")
    public ResultBody<Map<String, String>> userMetadata(@RequestParam(required = false) String bucket,
                                                        @RequestParam String objectName) {
        return ResultBody.success(metadataService.getUserMetadata(bucket, objectName));
    }

    @Operation(summary = "覆盖用户自定义元数据", description = "通过 copyObject + REPLACE 指令实现")
    @PutMapping("/user-metadata")
    public ResultBody<UploadResultVo> replaceUserMetadata(@RequestParam(required = false) String bucket,
                                                          @RequestParam String objectName,
                                                          @RequestBody KeyValueRequest request) {
        return ResultBody.success(metadataService.replaceUserMetadata(bucket, objectName, request.values()));
    }

    @Operation(summary = "设置对象标签", description = "标签可用于生命周期规则和业务分类")
    @PutMapping("/tags")
    public ResultBody<Void> setTags(@RequestParam(required = false) String bucket,
                                    @RequestParam String objectName,
                                    @RequestBody KeyValueRequest request) {
        metadataService.setObjectTags(bucket, objectName, request.values());
        return ResultBody.success();
    }

    @Operation(summary = "查询对象标签")
    @GetMapping("/tags")
    public ResultBody<Map<String, String>> tags(@RequestParam(required = false) String bucket,
                                                @RequestParam String objectName,
                                                @Parameter(description = "版本 ID，可空") @RequestParam(required = false) String versionId) {
        return ResultBody.success(metadataService.getObjectTags(bucket, objectName, versionId));
    }

    @Operation(summary = "删除对象标签")
    @DeleteMapping("/tags")
    public ResultBody<Void> deleteTags(@RequestParam(required = false) String bucket,
                                       @RequestParam String objectName,
                                       @RequestParam(required = false) String versionId) {
        metadataService.deleteObjectTags(bucket, objectName, versionId);
        return ResultBody.success();
    }

    @Operation(summary = "查询对象版本历史", description = "需要先把桶设置为版本控制 ENABLED")
    @GetMapping("/versions")
    public ResultBody<List<StorageObjectVo>> versions(@RequestParam(required = false) String bucket,
                                                      @RequestParam String objectName) {
        return ResultBody.success(metadataService.listVersions(bucket, objectName));
    }
}
