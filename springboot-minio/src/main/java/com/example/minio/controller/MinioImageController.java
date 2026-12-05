package com.example.minio.controller;

import com.example.common.result.ResultBody;
import com.example.minio.service.MinioImageService;
import com.example.minio.vo.UploadResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 头像、图片、缩略图场景。
 *
 * <p>对象存储最典型的用途之一就是图片服务。本 Controller 演示：</p>
 * <ul>
 *     <li>用户上传头像，原图保存在用户路径下。</li>
 *     <li>后端裁剪中心方形并生成缩略图。</li>
 *     <li>头像桶可开放匿名读取，让浏览器直接显示。</li>
 *     <li>不保存缩略图时，也可以在预览接口现场流式输出。</li>
 * </ul>
 */
@Tag(name = "06-图片与头像", description = "头像上传、图片上传、缩略图生成")
@RestController
@RequestMapping("/image")
public class MinioImageController {

    @Resource
    private MinioImageService imageService;

    @Operation(summary = "上传头像并生成缩略图", description = "对象路径示例：avatars/{userId}/avatar.jpg")
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<UploadResultVo> avatar(@RequestParam MultipartFile file,
                                             @Parameter(description = "用户 ID，用于隔离路径") @RequestParam String userId,
                                             @RequestParam(required = false) String bucket,
                                             @RequestParam(defaultValue = "false") boolean makePublic) {
        return ResultBody.success(imageService.uploadAvatar(file, userId, bucket, makePublic));
    }

    @Operation(summary = "上传普通图片", description = "默认放到 minio-public/images 下")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResultBody<UploadResultVo> upload(@RequestParam MultipartFile file,
                                             @RequestParam(required = false) String bucket,
                                             @RequestParam(required = false) String prefix) {
        return ResultBody.success(imageService.uploadImage(file, bucket, prefix));
    }

    @Operation(summary = "流式输出缩略图", description = "不保存缩略图对象，适合临时预览和教学演示")
    @GetMapping("/thumb")
    public void thumb(@RequestParam(required = false) String bucket,
                      @RequestParam String objectName,
                      @Parameter(description = "缩略图边长，默认读取配置") @RequestParam(required = false) Integer size,
                      HttpServletResponse response) {
        imageService.streamThumbnail(bucket, objectName, size, response);
    }
}
