package com.example.sharding.model.vo;

import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 客户出参（数据加密场景）
 *
 * <p>{@code realName}/{@code phone}/{@code idCard} 是<b>明文</b>：ShardingSphere 查询改写后从密文列取值并解密。
 * {@code cipherPreview} 是<b>绕开 ShardingSphere 驱动</b>、用 JDBC 直连物理库读到的密文快照，用来证明「库里确实没有明文」；
 * 若走驱动查 {@code *_cipher} 会抛框架的 ColumnNotFoundException（文案伪装成 MySQL 的 Unknown column）。
 * 读取失败时快照里只有 {@code _error}，成功时附带 {@code _source} 说明数据来源。
 */
@Data
public class TravelCustomerVo {

    /**
     * 客户 ID
     */
    private Long id;

    /**
     * 姓名（解密后的明文）
     */
    private String realName;

    /**
     * 手机号（解密后的明文）
     */
    private String phone;

    /**
     * 证件号（解密后的明文）
     */
    private String idCard;

    /**
     * 意向目的地（明文列，未被加密规则覆盖）
     */
    private String preferDestination;

    /**
     * 物理密文快照：key 为物理列名，value 为库中实际存储的内容
     */
    private Map<String, String> cipherPreview = new LinkedHashMap<String, String>();
}
