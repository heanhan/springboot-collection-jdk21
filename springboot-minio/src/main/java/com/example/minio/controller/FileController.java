package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.service.MinioAccessService;
import com.example.minio.service.MinioBucketService;
import com.example.minio.service.MinioObjectService;
import com.example.minio.starter.dto.FileInfo;
import com.example.minio.util.MinioObjectUtils;
import com.example.minio.vo.BucketSummaryVo;
import com.example.minio.vo.PresignedUrlVo;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.UploadResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * 兼容旧版 {@code /file/*} 接口的控制器。
 *
 * <p>本模块最早只有一个很薄的 MinIO 示例，接口都挂在 {@code /file} 下。为了不让历史调用方突然失效，
 * 这里保留原来的路径和基础返回形态，但内部已经切换到新的服务层：桶操作走 {@link MinioBucketService}，
 * 对象操作走 {@link MinioObjectService}，预签名走 {@link MinioAccessService}。</p>
 *
 * <p>学习新接口时优先看 {@code /tutorial/index} 里的分组接口；本控制器适合当作“旧接口如何迁移到新分层”
 * 的对照示例。</p>
 */
@Slf4j
@Tag(name = "90-旧接口兼容", description = "保留 /file/* 历史路径，内部复用新服务")
@RestController
@RequestMapping("/file")
public class FileController {

    @Resource
    private MinioBucketService bucketService;

    @Resource
    private MinioObjectService objectService;

    @Resource
    private MinioAccessService accessService;

    @Resource
    private MinioTutorialProperties properties;

    /**
     * 旧版上传接口。
     *
     * <p>原实现会把 {@code objectName} 当作目录前缀，并拼接原始文件名。这里保留这个语义：
     * {@code prefix} 传 {@code objectName}，{@code keepOriginalName=true}，同时先确保桶存在。</p>
     */
    @Operation(summary = "上传文件（旧路径）", description = "兼容 /file/uploadfile，objectName 作为目录前缀")
    @PostMapping("/uploadfile")
    public ResultBody<UploadResultVo> fileupload(@Parameter(description = "上传文件") @RequestParam MultipartFile uploadfile,
                                                 @Parameter(description = "桶名") @RequestParam String bucket,
                                                 @Parameter(description = "对象目录前缀，可为空") @RequestParam(required = false) String objectName) {
        bucketService.createBucket(bucket, null);
        return ResultBody.success(objectService.uploadMultipartFile(
                uploadfile,
                bucket,
                objectName,
                null,
                true,
                true,
                java.util.Map.of(),
                java.util.Map.of()
        ));
    }

    /**
     * 旧版桶列表。
     *
     * <p>原来返回 {@code List<String>}，这里继续返回桶名集合，避免已有前端解析逻辑被破坏。</p>
     */
    @Operation(summary = "列出所有桶（旧路径）", description = "返回桶名字符串列表")
    @GetMapping("/listBuckets")
    public ResultBody<List<String>> listBuckets() {
        List<String> names = new ArrayList<>();
        for (BucketSummaryVo bucket : bucketService.listBuckets()) {
            names.add(bucket.name());
        }
        return ResultBody.success(names);
    }

    /**
     * 旧版文件列表。
     *
     * <p>原接口递归列出桶内对象，并转换为旧的 {@link FileInfo}。这里使用新的 {@link MinioObjectService}
     * 递归列举，再映射回旧字段，便于理解“同一能力从薄工具类迁移到服务分层”的过程。</p>
     */
    @Operation(summary = "列出桶内文件（旧路径）", description = "递归列出对象并映射为旧 FileInfo")
    @GetMapping("/listFiles")
    public ResultBody<List<FileInfo>> listFiles(@Parameter(description = "桶名") @RequestParam(value = "bucket") String bucket) {
        List<FileInfo> fileInfos = new ArrayList<>();
        for (StorageObjectVo item : objectService.listObjects(bucket, null, true, 1000)) {
            fileInfos.add(toLegacyFileInfo(item));
        }
        return ResultBody.success(fileInfos);
    }

    /**
     * 旧版目录列表。
     *
     * <p>对象存储没有真实目录，所谓目录来自对象名公共前缀。新服务的 {@code listFolders} 用
     * {@code delimiter=/} 模拟目录，因此这里直接复用。</p>
     */
    @Operation(summary = "列出目录（旧路径）", description = "按对象前缀模拟目录")
    @GetMapping("/folderList")
    public ResultBody<List<String>> folderList(@Parameter(description = "桶名") @RequestParam(required = false) String bucketName,
                                               @Parameter(description = "目录前缀") @RequestParam(required = false) String prefix) {
        String bucket = StringUtils.hasText(bucketName) ? bucketName : properties.defaultBucket();
        return ResultBody.success(objectService.listFolders(bucket, prefix));
    }

    /**
     * 旧版下载接口。
     *
     * <p>这里不再手写流拷贝，而是交给 {@link MinioObjectService#download}，它能统一处理 Content-Disposition、
     * 缓存头和异常映射。</p>
     */
    @Operation(summary = "下载文件（旧路径）", description = "以附件方式下载")
    @GetMapping("/downloadFile")
    public void downloadFile(@Parameter(description = "桶名") @RequestParam String bucket,
                             @Parameter(description = "对象名") @RequestParam String filename,
                             HttpServletResponse response) {
        objectService.download(bucket, filename, false, response);
    }

    /**
     * 旧版删除对象。
     */
    @Operation(summary = "删除文件（旧路径）")
    @GetMapping("/deleteFile")
    public ResultBody<String> deleteFile(@RequestParam String bucket, @RequestParam String objectName) {
        objectService.deleteObject(bucket, objectName);
        return ResultBody.success("删除成功");
    }

    /**
     * 旧版删除桶。
     *
     * <p>默认保留旧语义：不强制清空桶。若要删除非空桶，新接口 {@code /bucket/delete?force=true} 更明确。</p>
     */
    @Operation(summary = "删除桶（旧路径）", description = "force=false 时桶非空会失败")
    @GetMapping("/deleteBucket")
    public ResultBody<String> deleteBucket(@RequestParam String bucket,
                                           @RequestParam(defaultValue = "false") boolean force) {
        bucketService.deleteBucket(bucket, force);
        return ResultBody.success("删除成功");
    }

    /**
     * 旧版复制对象。
     */
    @Operation(summary = "复制文件（旧路径）")
    @GetMapping("/copyObject")
    public ResultBody<UploadResultVo> copyObject(@RequestParam String sourceBucket,
                                                 @RequestParam String sourceObject,
                                                 @RequestParam String targetBucket,
                                                 @RequestParam String targetObject) {
        return ResultBody.success(objectService.copyObject(sourceBucket, sourceObject, targetBucket, targetObject, false));
    }

    /**
     * 旧版获取对象信息。
     *
     * <p>旧接口返回字符串，这里继续返回便于阅读的摘要字符串；结构化信息请看 {@code /object/stat}。</p>
     */
    @Operation(summary = "获取文件信息（旧路径）", description = "返回文本摘要，结构化信息请使用 /object/stat")
    @GetMapping("/getObjectInfo")
    public ResultBody<String> getObjectInfo(@RequestParam String bucket, @RequestParam String objectName) {
        StorageObjectVo stat = objectService.statObject(bucket, objectName);
        String info = """
                bucket=%s
                objectName=%s
                size=%s
                contentType=%s
                etag=%s
                lastModified=%s
                directUrl=%s
                """.formatted(stat.bucket(), stat.objectName(), stat.sizeReadable(), stat.contentType(),
                stat.etag(), stat.lastModified(), stat.directUrl());
        return ResultBody.success(info);
    }

    /**
     * 旧版预签名下载地址。
     *
     * <p>返回原始 URL 字符串，兼容旧调用方；教程新接口 {@code /access/presign-get} 会返回更完整的有效期信息。</p>
     */
    @Operation(summary = "获取预签名下载地址（旧路径）")
    @GetMapping("/getPresignedObjectUrl")
    public ResultBody<String> getPresignedObjectUrl(@RequestParam String bucket,
                                                    @RequestParam String objectName,
                                                    @RequestParam Integer expires) {
        PresignedUrlVo presigned = accessService.presignGet(bucket, objectName, expires);
        return ResultBody.success(presigned.url());
    }

    /**
     * 旧版列出所有桶的所有文件。
     *
     * <p>这是一个“聚合列举”示例：先列桶，再逐桶列对象。生产环境不建议直接暴露，因为它可能返回大量数据，
     * 通常要加权限、分页和业务桶白名单。</p>
     */
    @Operation(summary = "列出所有文件（旧路径）", description = "遍历所有桶并递归列出对象")
    @GetMapping("/listAllFile")
    public ResultBody<List<FileInfo>> listAllFile() {
        List<FileInfo> fileInfos = new ArrayList<>();
        for (BucketSummaryVo bucket : bucketService.listBuckets()) {
            for (StorageObjectVo object : objectService.listObjects(bucket.name(), null, true, 1000)) {
                fileInfos.add(toLegacyFileInfo(object));
            }
        }
        return ResultBody.success(fileInfos);
    }

    /**
     * 将新视图对象转换成旧的 {@link FileInfo} 结构。
     */
    private FileInfo toLegacyFileInfo(StorageObjectVo object) {
        FileInfo fileInfo = new FileInfo();
        fileInfo.setFilename(object.objectName());
        fileInfo.setDirectory(object.directory());
        fileInfo.setSize(StringUtils.hasText(object.sizeReadable()) ? object.sizeReadable() : MinioObjectUtils.encodePath(String.valueOf(object.size())));
        return fileInfo;
    }
}
