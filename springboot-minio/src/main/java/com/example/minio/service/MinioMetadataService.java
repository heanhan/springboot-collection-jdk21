package com.example.minio.service;

import com.example.minio.vo.StorageObjectVo;
import com.example.minio.vo.UploadResultVo;

import java.util.List;
import java.util.Map;

/**
 * 对象元数据与版本能力。
 *
 * <p>很多业务不只需要“文件在哪里”，还需要知道文件属于谁、哪个业务单、是否敏感、是否可以删除。
 * MinIO 提供两类常见方式：</p>
 * <ul>
 *     <li>User Metadata：跟随对象的自定义请求头，适合业务扩展字段。</li>
 *     <li>Object Tags：标准标签，可参与生命周期规则，适合分类治理。</li>
 *     <li>Version：开启版本控制后可查看对象历史版本与删除标记。</li>
 * </ul>
 */
public interface MinioMetadataService {

    /**
     * 查询用户自定义元数据。
     */
    Map<String, String> getUserMetadata(String bucket, String objectName);

    /**
     * 覆盖对象的用户自定义元数据。
     *
     * <p>S3/MinIO 元数据通常不能原地修改，常见做法是复制对象到自身并指定 {@code REPLACE} 元数据指令。</p>
     */
    UploadResultVo replaceUserMetadata(String bucket, String objectName, Map<String, String> metadata);

    /**
     * 设置对象标签。
     */
    void setObjectTags(String bucket, String objectName, Map<String, String> tags);

    /**
     * 查询对象标签。
     */
    Map<String, String> getObjectTags(String bucket, String objectName, String versionId);

    /**
     * 删除对象标签。
     */
    void deleteObjectTags(String bucket, String objectName, String versionId);

    /**
     * 列举对象版本。需要桶开启版本控制。
     */
    List<StorageObjectVo> listVersions(String bucket, String objectName);
}
