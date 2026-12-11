package com.example.sharding.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 旅游客户（<b>字段加密</b>示例表，仅在 profile = encrypt 下可用）
 *
 * <p>实体里写的是<b>逻辑列</b>（真实姓名、手机号、证件号），物理表里只有密文列：
 * <pre>
 *   realName -&gt; real_name_cipher   （AES 可逆）
 *   phone    -&gt; phone_cipher      （AES 可逆）
 *                        + phone_assisted（MD5 摘要，支撑等值查询）
 *   idCard   -&gt; id_card_cipher     （AES 可逆）
 * </pre>
 * 映射关系全部由 {@code encrypt-rule.yaml} 声明，业务代码看不到密文列，SQL 由框架改写。
 *
 * <p>必须清楚的两点局限（详见 docs 学习文档）：
 * <br>1）加密列只支持等值查询，{@code LIKE}、排序、聚合无法命中密文列；
 * <br>2）查询返回的是密文列内容，ShardingSphere 不负责解密，需要应用侧用同一算法与密钥还原明文。
 */
@Getter
@Setter
@ToString(callSuper = true)
@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "t_travel_customer")
public class TravelCustomer extends BaseEntity {

    /**
     * 真实姓名（逻辑列，物理存储为 real_name_cipher）
     */
    private String realName;

    /**
     * 手机号（逻辑列，物理存储为 phone_cipher 与 phone_assisted）
     */
    private String phone;

    /**
     * 证件号（逻辑列，物理存储为 id_card_cipher）
     */
    private String idCard;

    /**
     * 偏好目的地，普通列，用于对比「加密列 + 普通列」混合查询时的 SQL 改写效果
     */
    private String preferDestination;
}
