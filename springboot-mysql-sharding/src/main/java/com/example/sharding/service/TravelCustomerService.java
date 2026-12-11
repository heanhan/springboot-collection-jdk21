package com.example.sharding.service;

import com.example.sharding.model.dto.TravelCustomerDto;
import com.example.sharding.model.vo.TravelCustomerVo;

import java.util.List;
import java.util.Map;

/**
 * 客户服务 —— 数据加密场景（profile = encrypt）
 */
public interface TravelCustomerService {

    /**
     * 新增客户：入参明文，落库密文
     */
    TravelCustomerVo create(TravelCustomerDto dto);

    /**
     * 按主键查询：返回解密后的明文，同时附带物理密文快照
     */
    TravelCustomerVo getById(Long id);

    /**
     * 按手机号等值查询：SQL 被改写成查 phone_assisted（MD5 辅助列），这是加密列最可靠的查询方式
     */
    List<TravelCustomerVo> listByPhone(String phone);

    /**
     * 按姓名等值查询：走 AES 密文列等值匹配（确定性加密下同一明文得到同一密文）
     */
    List<TravelCustomerVo> listByRealName(String realName);

    /**
     * 查询全部客户
     */
    List<TravelCustomerVo> listAll();

    /**
     * 反面示例：对加密列做 LIKE 前缀匹配
     *
     * @return 说明文本 + 实际返回行数，用于确认「密文不具备前缀特性，LIKE 查不到预期数据」
     */
    Map<String, Object> unsupportedLikeDemo(String prefix);
}
