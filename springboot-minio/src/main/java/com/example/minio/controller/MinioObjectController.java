package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.config.MinioTutorialProperties;
import com.example.minio.dto.TextUploadRequest;
import com.example.minio.service.MinioObjectService;
import com.example.minio.vo.LocalFileVo;
import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.TextPreviewVo;
import com.example.minio.vo.UploadResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 对象基础操作与查看场景。
 *
 * <p>这个 Controller 是模块核心，覆盖真实项目最常见的文件操作：</p>
 * <ul>
 *     <li>上传浏览器文件：表单上传、批量上传。</li>
 *     <li>上传文本/报表：字符串直接入对象存储。</li>
 *     <li>浏览文件：递归列表、目录层级浏览。</li>
 *     <li>查看文件：在线预览、Range 分块预览、文本截断预览。</li>
 *     <li>维护文件：复制、移动/重命名、删除、批量删除、清理目录。</li>
 * </ul>
 *
 * <p><b>注意</b>：下载接口直接写 {@link HttpServletResponse}，不能返回对象给统一响应包装器，
 * 否则二进制文件体会被包装成 JSON，导致浏览器拿不到文件内容。</p>
 */
@Tag(name = "02-对象查看与维护", description = "上传、列表、详情、下载、预览、复制、移动、删除")
@RestController
@RequestMapping("/object")
public class MinioObjectController {

    @Resource
    private MinioObjectService objectService;

    @Resource
    private MinioTutorialProperties properties;

    @Operation(summary = "上传浏览器文件", description = "multipart/form-data 表单上传，默认自动生成唯一对象名")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<UploadResultVo> upload(@RequestParam MultipartFile file,
                                             @RequestParam(required = false) String bucket,
                                             @RequestParam(required = false) String prefix,
                                             @RequestParam(required = false) String objectName,
                                             @RequestParam(defaultValue = "false") boolean keepOriginalName,
                                             @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.uploadMultipartFile(
                file,
                bucket,
                prefix,
                objectName,
                keepOriginalName,
                overwrite,
                Map.of(),
                Map.of()
        ));
    }

    @Operation(summary = "上传文本内容", description = "业务系统生成配置、笔记、协议文本时常用")
    @PostMapping("/upload-text")
    public ResultBody<UploadResultVo> uploadText(@RequestBody TextUploadRequest request) {
        return ResultBody.success(objectService.uploadText(request));
    }

    @Operation(summary = "上传简单演示文件", description = "不需要上传真实文件即可创建 demo.txt，适合学习列表和预览")
    @PostMapping("/create-demo")
    public ResultBody<UploadResultVo> createDemo(@RequestParam(required = false) String bucket,
                                                 @RequestParam(required = false) String objectName,
                                                 @RequestParam(defaultValue = "true") boolean overwrite) {
        String targetBucket = bucket == null ? properties.defaultBucket() : bucket;
        String targetObject = objectName == null ? "demo/hello.txt" : objectName;
        return ResultBody.success(objectService.uploadText(new TextUploadRequest(
                targetBucket,
                targetObject,
                "Hello MinIO\n上传时间: " + System.currentTimeMillis() + "\n这是 springboot-minio 教程创建的演示文本。",
                "text/plain",
                overwrite,
                Map.of("source", "tutorial", "encoding", "utf-8"),
                Map.of("type", "demo")
        )));
    }

    @Operation(summary = "批量上传多个文件", description = "真实业务：多张凭证、多个附件一次提交")
    @PostMapping(value = "/upload-multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<List<UploadResultVo>> uploadMultiple(@RequestParam("files") MultipartFile[] files,
                                                           @RequestParam(required = false) String bucket,
                                                           @RequestParam(required = false) String prefix,
                                                           @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.uploadMultiple(files, bucket, prefix, overwrite));
    }

    @Operation(summary = "列出对象", description = "prefix 传目录即可浏览；recursive=true 时返回全部子文件")
    @GetMapping("/list")
    public ResultBody<List<StorageObjectVo>> list(@RequestParam(required = false) String bucket,
                                                  @RequestParam(required = false) String prefix,
                                                  @RequestParam(defaultValue = "false") boolean recursive,
                                                  @RequestParam(defaultValue = "100") int maxKeys) {
        return ResultBody.success(objectService.listObjects(bucket, prefix, recursive, maxKeys));
    }

    @Operation(summary = "只列目录", description = "对象存储没有真实目录，这里通过 delimiter=/ 模拟目录列表")
    @GetMapping("/folders")
    public ResultBody<List<String>> folders(@RequestParam(required = false) String bucket,
                                            @RequestParam(required = false) String prefix) {
        return ResultBody.success(objectService.listFolders(bucket, prefix));
    }

    @Operation(summary = "查询对象详情", description = "返回大小、类型、ETag、修改时间、元数据和标签")
    @GetMapping("/stat")
    public ResultBody<StorageObjectVo> stat(@RequestParam(required = false) String bucket,
                                            @RequestParam String objectName) {
        return ResultBody.success(objectService.statObject(bucket, objectName));
    }

    @Operation(summary = "判断对象是否存在")
    @GetMapping("/exists")
    public ResultBody<Boolean> exists(@RequestParam(required = false) String bucket,
                                      @RequestParam String objectName) {
        return ResultBody.success(objectService.objectExists(bucket, objectName));
    }

    @Operation(summary = "附件下载", description = "走后端鉴权下载，Content-Disposition 为 attachment")
    @GetMapping("/download")
    public void download(@RequestParam(required = false) String bucket,
                         @RequestParam String objectName,
                         HttpServletResponse response) {
        objectService.download(bucket, objectName, false, response);
    }

    @Operation(summary = "浏览器在线预览", description = "图片、PDF、文本等可 inline 打开；其他类型仍走浏览器默认处理")
    @GetMapping("/preview")
    public void preview(@RequestParam(required = false) String bucket,
                        @RequestParam String objectName,
                        HttpServletResponse response) {
        objectService.download(bucket, objectName, true, response);
    }

    @Operation(summary = "Range 分段预览", description = "支持视频/音频拖动进度条，浏览器会发送 Range 请求头")
    @GetMapping("/range")
    public void range(@RequestParam(required = false) String bucket,
                      @RequestParam String objectName,
                      @Parameter(description = "HTTP Range 请求头，例如 bytes=0-1023")
                      @RequestHeader(value = "Range", required = false) String range,
                      @RequestParam(defaultValue = "true") boolean inline,
                      HttpServletResponse response) {
        objectService.downloadRange(bucket, objectName, range, inline, response);
    }

    @Operation(summary = "文本预览", description = "读取对象前 N 个字节并返回，避免大文件占满内存")
    @GetMapping("/text-preview")
    public ResultBody<TextPreviewVo> textPreview(@RequestParam(required = false) String bucket,
                                                 @RequestParam String objectName) {
        return ResultBody.success(objectService.previewText(bucket, objectName));
    }

    @Operation(summary = "下载到服务器本地目录", description = "演示 MinIO 作为文件中心，业务节点按需缓存文件")
    @GetMapping("/download-to-local")
    public ResultBody<LocalFileVo> downloadToLocal(@RequestParam(required = false) String bucket,
                                                   @RequestParam String objectName,
                                                   @RequestParam(required = false) String targetRelativePath) {
        return ResultBody.success(objectService.downloadToLocal(bucket, objectName, targetRelativePath));
    }

    @Operation(summary = "复制对象", description = "适合文件归档、模板复制、跨桶迁移")
    @PostMapping("/copy")
    public ResultBody<UploadResultVo> copy(@RequestParam String sourceBucket,
                                           @RequestParam String sourceObjectName,
                                           @RequestParam String targetBucket,
                                           @RequestParam(required = false) String targetObjectName,
                                           @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.copyObject(sourceBucket, sourceObjectName,
                targetBucket, targetObjectName, overwrite));
    }

    @Operation(summary = "移动或重命名对象", description = "对象存储移动通常等于复制后删除源对象")
    @PostMapping("/move")
    public ResultBody<UploadResultVo> move(@RequestParam String sourceBucket,
                                           @RequestParam String sourceObjectName,
                                           @RequestParam(required = false) String targetBucket,
                                           @RequestParam(required = false) String targetObjectName,
                                           @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.moveObject(sourceBucket, sourceObjectName,
                targetBucket, targetObjectName, overwrite));
    }

    @Operation(summary = "删除单个对象")
    @DeleteMapping("/delete")
    public ResultBody<Void> delete(@RequestParam(required = false) String bucket,
                                   @RequestParam String objectName) {
        objectService.deleteObject(bucket, objectName);
        return ResultBody.success();
    }

    @Operation(summary = "批量删除对象", description = "适合前端勾选多个文件删除")
    @DeleteMapping("/delete-batch")
    public ResultBody<Integer> deleteBatch(@RequestParam(required = false) String bucket,
                                           @RequestBody List<String> objectNames) {
        return ResultBody.success(objectService.deleteObjects(bucket, objectNames));
    }

    @Operation(summary = "移动到回收站", description = "复制到 recycle/{date}/{原对象名} 后删除源对象，模拟软删除")
    @PostMapping("/recycle-move")
    public ResultBody<UploadResultVo> recycleMove(@RequestParam(required = false) String bucket,
                                                  @RequestParam String objectName,
                                                  @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.moveToRecycle(bucket, objectName, overwrite));
    }

    @Operation(summary = "从回收站恢复", description = "解析 recycle 对象名中的原始路径，复制回去并删除回收对象")
    @PostMapping("/recycle-restore")
    public ResultBody<UploadResultVo> recycleRestore(@RequestParam(required = false) String bucket,
                                                     @RequestParam String recycleObjectName,
                                                     @RequestParam(defaultValue = "false") boolean overwrite) {
        return ResultBody.success(objectService.restoreFromRecycle(bucket, recycleObjectName, overwrite));
    }

    @Operation(summary = "删除某个目录前缀", description = "演示清理 temp/uploads 这类临时目录")
    @DeleteMapping("/delete-prefix")
    public ResultBody<Integer> deletePrefix(@RequestParam(required = false) String bucket,
                                            @RequestParam String prefix) {
        return ResultBody.success(objectService.deletePrefix(bucket, prefix));
    }
}
