package com.example.minio.service;

import com.example.minio.vo.BucketSummaryVo;
import com.example.minio.vo.StorageStatsVo;

import java.util.List;
import java.util.Map;

/**
 * MinIO 桶管理能力。
 *
 * <p>“桶”近似对象存储里的命名空间。学习时不要只背 API，要理解业务边界：通常按业务域、环境、
 * 访问策略拆桶，例如头像桶、文档桶、导出桶、临时桶。</p>
 */
public interface MinioBucketService {

    /**
     * 列举所有桶。
     */
    List<BucketSummaryVo> listBuckets();

    /**
     * 创建桶，已存在时幂等跳过。
     */
    BucketSummaryVo createBucket(String bucket, String region);

    /**
     * 判断桶是否存在。
     */
    boolean exists(String bucket);

    /**
     * 删除桶。
     *
     * @param force true 时先删除桶内对象再删除桶
     */
    void deleteBucket(String bucket, boolean force);

    /**
     * 设置桶为匿名只读，便于公共静态资源直链访问。
     */
    void setPublicRead(String bucket);

    /**
     * 查询桶策略 JSON。
     */
    String getPolicy(String bucket);

    /**
     * 删除桶策略，恢复为私有访问。
     */
    void clearPolicy(String bucket);

    /**
     * 开启或暂停版本控制。
     */
    void setVersioning(String bucket, boolean enabled);

    /**
     * 查询版本控制状态。
     */
    String getVersioning(String bucket);

    /**
     * 给某个前缀设置过期天数，常用于临时目录自动清理。
     */
    void setPrefixExpiration(String bucket, String prefix, int days);

    /**
     * 查询生命周期规则。
     */
    List<Map<String, Object>> listLifecycleRules(String bucket);

    /**
     * 删除生命周期配置。
     */
    void deleteLifecycle(String bucket);

    /**
     * 设置桶标签。
     */
    void setTags(String bucket, Map<String, String> tags);

    /**
     * 查询桶标签。
     */
    Map<String, String> getTags(String bucket);

    /**
     * 删除桶标签。
     */
    void deleteTags(String bucket);

    /**
     * 初始化教程所需桶。
     */
    List<BucketSummaryVo> ensureTutorialBuckets();

    /**
     * 统计当前 MinIO 实例中各桶的对象数量和容量。
     */
    StorageStatsVo stats();
}
