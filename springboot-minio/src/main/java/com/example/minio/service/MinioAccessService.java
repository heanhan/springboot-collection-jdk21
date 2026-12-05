package com.example.minio.service;

import com.example.minio.vo.PresignedFormVo;
import com.example.minio.vo.PresignedUrlVo;

/**
 * 访问控制与临时凭证服务。
 *
 * <p>这是对象存储在生产中最常用的能力之一：应用服务器负责鉴权和签发临时 URL，真正的文件流量
 * 由浏览器/客户端直接访问 MinIO，避免大文件穿过业务应用。</p>
 */
public interface MinioAccessService {

    /**
     * 生成 GET 预签名 URL，用于临时分享下载或私有图片展示。
     */
    PresignedUrlVo presignGet(String bucket, String objectName, Integer expiresSeconds);

    /**
     * 生成 PUT 预签名 URL，客户端可用 {@code curl -T} 或 fetch PUT 上传。
     */
    PresignedUrlVo presignPut(String bucket, String objectName, Integer expiresSeconds);

    /**
     * 生成浏览器 multipart/form-data 直传参数。
     */
    PresignedFormVo presignForm(String bucket, String objectName, Integer expiresMinutes);

    /**
     * 返回匿名直链路径，调用方需确保桶已开放公共读。
     */
    String directUrl(String bucket, String objectName);
}
