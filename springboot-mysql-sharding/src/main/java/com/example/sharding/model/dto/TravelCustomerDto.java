package com.example.sharding.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 客户入参 —— 数据加密场景使用
 *
 * <p>这里填写的都是<b>明文</b>。ShardingSphere 的 EncryptRule 会在 INSERT 时把明文写入 *_cipher 密文列，
 * 在 SELECT 时把逻辑列名改写为密文列名并把结果解密回明文，业务代码全程不需要调用加密工具。
 */
@Data
public class TravelCustomerDto {

    /**
     * 真实姓名：加密列，对应物理列 real_name_cipher（AES）
     */
    @NotBlank(message = "姓名不能为空")
    private String realName;

    /**
     * 手机号：加密列，对应物理列 phone_cipher（AES）+ phone_assisted（MD5 辅助列，支持等值查询）
     */
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
    private String phone;

    /**
     * 证件号：加密列，对应物理列 id_card_cipher（AES）
     */
    @NotBlank(message = "证件号不能为空")
    private String idCard;

    /**
     * 意向目的地：明文列，不参与加密，用于对比「加密列与非加密列」在同一张表上的行为
     */
    private String preferDestination;
}
