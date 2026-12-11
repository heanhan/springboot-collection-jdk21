package com.example.sharding.dao;

import com.example.sharding.entity.TravelCustomer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 客户 DAO —— 配合「数据加密」场景（profile: encrypt）
 *
 * <p>实体里写的是逻辑列 real_name / phone / id_card，物理表里只有 *_cipher 密文列，
 * 列名的替换完全由 ShardingSphere 的 EncryptRule 在 SQL 改写阶段完成，业务代码对加密无感知。
 *
 * <p>各查询方式的实际效果（务必结合日志理解）：
 * <table border="1">
 *   <caption>加密列查询能力边界</caption>
 *   <tr><th>条件</th><th>能否命中</th><th>原因</th></tr>
 *   <tr><td>where phone = ?</td><td>可以</td><td>改写成 phone_assisted = MD5(明文+salt)，辅助查询列专为等值而建</td></tr>
 *   <tr><td>where real_name = ?</td><td>可以</td><td>AES 确定性加密（固定密钥 + 固定 IV 策略）下同一明文密文相同</td></tr>
 *   <tr><td>where phone like '138%'</td><td>不行</td><td>未配置 likeQuery 加密器，密文不具备前缀匹配特性，会查出错误结果</td></tr>
 *   <tr><td>where phone in (?, ?)</td><td>可以</td><td>IN 中每个值分别做摘要后改写</td></tr>
 * </table>
 */
@Repository
public interface TravelCustomerDao extends JpaRepository<TravelCustomer, Long>, JpaSpecificationExecutor<TravelCustomer> {

    /**
     * 加密列等值查询：演示「按明文手机号查客户」，SQL 被改写成查 phone_assisted
     */
    List<TravelCustomer> findByPhone(String phone);

    /**
     * 加密列等值查询：按姓名查
     */
    List<TravelCustomer> findByRealName(String realName);

    /**
     * 非加密列查询：prefer_destination 是明文列，不受加密规则影响
     */
    List<TravelCustomer> findByPreferDestination(String preferDestination);

    /**
     * 反面示例专用：对加密列做 LIKE 前缀匹配（生成 {@code phone like '138%'}）
     */
    List<TravelCustomer> findByPhoneStartingWith(String prefix);
}
