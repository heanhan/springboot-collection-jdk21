package com.example.minio.service;

import com.example.minio.vo.UploadResultVo;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * 图片头像与缩略图场景。
 *
 * <p>这是业务系统最常见的对象存储应用之一：用户上传头像/商品图，后端保存原图并生成小图。
 * 教学重点是“原图保留、缩略图另存、按业务路径组织”，不是简单传一个文件。</p>
 */
public interface MinioImageService {

    /**
     * 上传头像，同时生成固定尺寸缩略图。
     *
     * @param file 图片文件
     * @param userId 用户 ID，用于生成稳定对象路径
     * @param bucket 目标桶，空则使用头像桶
     * @param makePublic 是否将头像桶设为匿名可读
     */
    UploadResultVo uploadAvatar(MultipartFile file, String userId, String bucket, boolean makePublic);

    /**
     * 上传普通图片到相册/商品图目录。
     */
    UploadResultVo uploadImage(MultipartFile file, String bucket, String prefix);

    /**
     * 按需流式生成缩略图，适合临时预览，不额外保存缩略图对象。
     */
    void streamThumbnail(String bucket, String objectName, Integer size, HttpServletResponse response);
}
